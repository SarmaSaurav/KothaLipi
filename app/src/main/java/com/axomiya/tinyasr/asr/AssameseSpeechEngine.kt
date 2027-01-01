package com.axomiya.tinyasr.asr

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.net.Uri
import android.os.Process
import android.util.Log
import com.axomiya.tinyasr.data.TranscriptSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread
import kotlin.math.sqrt

enum class EnginePhase {
    INITIALIZING,
    EXTRACTING,
    LOADING,
    READY,
    LISTENING,
    FINALIZING,
    TRANSCRIBING_FILE,
    ERROR,
}

enum class DecodingMode(val beam: Int, val lowCpu: Boolean) {
    ACCURATE(beam = 4, lowCpu = false),
    FAST(beam = 1, lowCpu = true),
}

data class CompletedSessionEvent(
    val text: String,
    val source: TranscriptSource,
    val titleHint: String?,
    val durationMs: Long,
    val srtContent: String?,
    val timestamp: Long = System.nanoTime(),
)

data class SpeechUiState(
    val phase: EnginePhase = EnginePhase.INITIALIZING,
    val extractProgress: Float = 0f,
    val committedText: String = "",
    val partialText: String = "",
    val partialNeedsSpace: Boolean = false,
    val audioLevel: Float = 0f,
    val decodingMode: DecodingMode = DecodingMode.ACCURATE,
    val recognitionLanguage: RecognitionLanguage = RecognitionLanguage.ASSAMESE,
    val detectedLanguage: String? = null, // "as" or "en" once resolved
    val isDetectingLanguage: Boolean = false,
    val polishOptions: PolishOptions = PolishOptions(),
    val chunkMs: Int = 0,
    val engineVersion: Int = 0,
    val modelLanguages: String = "",
    val activeFileName: String? = null,
    val fileProgress: Float = 0f,
    val lastSource: TranscriptSource = TranscriptSource.MIC,
    val lastDurationMs: Long = 0L,
    val lastSrtContent: String? = null,
    val completedSession: CompletedSessionEvent? = null,
    val errorMessage: String? = null,
) {
    val hasAnyText: Boolean get() = committedText.isNotBlank() || partialText.isNotBlank()
    val fullTranscript: String get() = committedText
}

/**
 * Owns the native TinyASR model handles (bundled Assamese + optional lazy-loaded English & `tinylid`)
 * and handles both live microphone dictation and offline voice-note/audio file transcription.
 */
class AssameseSpeechEngine(
    private val appContext: Context,
    private val packManager: LanguagePackManager,
) {
    private val _state = MutableStateFlow(SpeechUiState())
    val state: StateFlow<SpeechUiState> = _state.asStateFlow()

    @Volatile
    private var asModelsPtr: Long = 0L

    @Volatile
    private var enModelsPtr: Long = 0L

    @Volatile
    private var lidPtr: Long = 0L

    @Volatile
    private var extractedPaths: ModelPaths? = null

    private val modelLock = Any()
    private val isRecording = AtomicBoolean(false)
    private val cancelFileFlag = AtomicBoolean(false)

    @Volatile
    private var pendingFileRequest: Pair<Uri, String>? = null

    @Volatile
    private var workerThread: Thread? = null

    fun initialize() {
        val current = _state.value.phase
        if (current != EnginePhase.INITIALIZING && current != EnginePhase.ERROR) return

        _state.update {
            it.copy(phase = EnginePhase.EXTRACTING, extractProgress = 0f, errorMessage = null)
        }

        thread(name = "TinyAsrInit", isDaemon = true) {
            try {
                val paths = ModelExtractor.ensureExtracted(appContext) { progress ->
                    _state.update { it.copy(extractProgress = progress) }
                }
                extractedPaths = paths
                packManager.refresh()

                _state.update { it.copy(phase = EnginePhase.LOADING) }

                val ptr = synchronized(modelLock) {
                    if (asModelsPtr != 0L) {
                        asModelsPtr
                    } else {
                        TinyAsrNative.nativeLoadModels(
                            asrPath = paths.asrPath,
                            vadPath = paths.vadPath,
                            paraPath = paths.paraPath,
                            threads = 0,
                        ).also { asModelsPtr = it }
                    }
                }

                val version = TinyAsrNative.nativeVersion()
                val chunkMs = TinyAsrNative.nativeChunkMs(ptr)
                val langs = TinyAsrNative.nativeLanguages(ptr)

                Log.i(TAG, "TinyASR v$version ready (chunk=${chunkMs}ms, langs=$langs)")
                _state.update {
                    it.copy(
                        phase = EnginePhase.READY,
                        engineVersion = version,
                        chunkMs = chunkMs,
                        modelLanguages = langs,
                        errorMessage = null,
                    )
                }

                val pending = pendingFileRequest
                pendingFileRequest = null
                if (pending != null) {
                    transcribeAudioUri(pending.first, pending.second)
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to initialize TinyASR", t)
                _state.update {
                    it.copy(
                        phase = EnginePhase.ERROR,
                        errorMessage = t.message ?: t.javaClass.simpleName,
                    )
                }
            }
        }
    }

    private fun ensureEnglishModelLoaded(): Long {
        synchronized(modelLock) {
            if (enModelsPtr != 0L) return enModelsPtr
            val enFile = packManager.englishModelFile
            if (!enFile.exists()) {
                throw IllegalStateException("English language pack is not installed")
            }
            val paths = extractedPaths ?: throw IllegalStateException("Base models not ready")
            return TinyAsrNative.nativeLoadModels(
                asrPath = enFile.absolutePath,
                vadPath = paths.vadPath,
                paraPath = paths.paraPath,
                threads = 0,
            ).also {
                enModelsPtr = it
                Log.i(TAG, "Loaded optional English model pack")
            }
        }
    }

    private fun ensureLidLoaded(): Long {
        synchronized(modelLock) {
            if (lidPtr != 0L) return lidPtr
            val lidFile = packManager.tinyLidModelFile
            if (!lidFile.exists()) return 0L
            val vadPath = extractedPaths?.vadPath
            return try {
                TinyAsrNative.nativeLidLoad(
                    lidPath = lidFile.absolutePath,
                    vadPath = vadPath,
                    threads = 0,
                ).also {
                    lidPtr = it
                    Log.i(TAG, "Loaded optional tinylid model")
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to load tinylid", t)
                0L
            }
        }
    }

    fun unloadEnglishModel() {
        synchronized(modelLock) {
            if (enModelsPtr != 0L) {
                TinyAsrNative.nativeFreeModels(enModelsPtr)
                enModelsPtr = 0L
            }
        }
        if (_state.value.recognitionLanguage != RecognitionLanguage.ASSAMESE) {
            _state.update { it.copy(recognitionLanguage = RecognitionLanguage.ASSAMESE, detectedLanguage = null) }
        }
    }

    fun unloadTinyLid() {
        synchronized(modelLock) {
            if (lidPtr != 0L) {
                TinyAsrNative.nativeLidFree(lidPtr)
                lidPtr = 0L
            }
        }
        if (_state.value.recognitionLanguage == RecognitionLanguage.AUTO) {
            _state.update { it.copy(recognitionLanguage = RecognitionLanguage.ASSAMESE, detectedLanguage = null) }
        }
    }

    fun setDecodingMode(mode: DecodingMode) {
        _state.update { it.copy(decodingMode = mode) }
    }

    fun setRecognitionLanguage(language: RecognitionLanguage) {
        val packs = packManager.state.value
        val resolved = when (language) {
            RecognitionLanguage.ENGLISH -> if (packs.hasEnglishPack) RecognitionLanguage.ENGLISH else RecognitionLanguage.ASSAMESE
            RecognitionLanguage.AUTO -> if (packs.hasEnglishPack && packs.hasTinyLid) {
                RecognitionLanguage.AUTO
            } else if (packs.hasEnglishPack) {
                RecognitionLanguage.ENGLISH
            } else {
                RecognitionLanguage.ASSAMESE
            }
            RecognitionLanguage.ASSAMESE -> RecognitionLanguage.ASSAMESE
        }
        _state.update { it.copy(recognitionLanguage = resolved, detectedLanguage = null) }
    }

    fun setPolishOptions(options: PolishOptions) {
        _state.update { it.copy(polishOptions = options) }
    }

    fun applyPolishToCurrentTranscript() {
        val current = _state.value
        if (current.phase == EnginePhase.LISTENING || current.phase == EnginePhase.TRANSCRIBING_FILE) return
        val polished = AssameseTextPolisher.polish(current.committedText, current.polishOptions)
        _state.update { it.copy(committedText = polished) }
    }

    fun updateTranscript(newText: String) {
        if (_state.value.phase == EnginePhase.LISTENING || _state.value.phase == EnginePhase.TRANSCRIBING_FILE) return
        _state.update {
            it.copy(committedText = newText, partialText = "", partialNeedsSpace = false)
        }
    }

    fun clearTranscript(): String {
        val previous = _state.value.committedText
        _state.update {
            it.copy(
                committedText = "",
                partialText = "",
                partialNeedsSpace = false,
                detectedLanguage = null,
                lastSrtContent = null,
                lastDurationMs = 0L,
                lastSource = TranscriptSource.MIC,
            )
        }
        return previous
    }

    fun consumeCompletedSession() {
        _state.update { it.copy(completedSession = null) }
    }

    private fun polishIfAssamese(text: String, lang: String, opts: PolishOptions): String {
        return if (lang == ASSAMESE_LANG_CODE) AssameseTextPolisher.polish(text, opts) else text
    }

    private fun detectLanguageCode(pcm: FloatArray, count: Int): String {
        val lid = ensureLidLoaded()
        if (lid == 0L || count < SAMPLE_RATE / 4) return ASSAMESE_LANG_CODE
        val res = TinyAsrNative.nativeLidDetect(lid, pcm, count, "as,en")
        val code = res.substringBefore(':').lowercase()
        Log.i(TAG, "tinylid result='$res' -> '$code'")
        return if (code == ENGLISH_LANG_CODE && packManager.state.value.hasEnglishPack) {
            ENGLISH_LANG_CODE
        } else {
            ASSAMESE_LANG_CODE
        }
    }

    private fun modelPtrFor(lang: String): Long {
        return if (lang == ENGLISH_LANG_CODE) ensureEnglishModelLoaded() else asModelsPtr
    }

    @SuppressLint("MissingPermission")
    fun startListening(freshSession: Boolean = false) {
        if (_state.value.phase != EnginePhase.READY) return
        if (asModelsPtr == 0L) return
        if (!isRecording.compareAndSet(false, true)) return

        val mode = _state.value.decodingMode
        val polishOpts = _state.value.polishOptions
        val requestedLang = _state.value.recognitionLanguage
        val useAuto = requestedLang == RecognitionLanguage.AUTO &&
            packManager.state.value.hasEnglishPack &&
            packManager.state.value.hasTinyLid
        val baseText = if (freshSession) "" else _state.value.committedText
        val startMs = System.currentTimeMillis()

        _state.update {
            it.copy(
                phase = EnginePhase.LISTENING,
                committedText = baseText,
                partialText = "",
                partialNeedsSpace = false,
                audioLevel = 0f,
                detectedLanguage = if (useAuto) null else requestedLang.code,
                isDetectingLanguage = useAuto,
                lastSource = TranscriptSource.MIC,
                lastSrtContent = null,
                errorMessage = null,
            )
        }

        workerThread = thread(name = "TinyAsrMic", isDaemon = true) {
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
            TinyAsrNative.nativePinBigCores()

            var sessionPtr = 0L
            var activeLang = if (useAuto) ASSAMESE_LANG_CODE else requestedLang.code
            var recorder: AudioRecord? = null
            val assembler = TranscriptAssembler(baseText)

            val autoBuffer = if (useAuto) FloatArray(LID_LIVE_SAMPLES + CHUNK_SAMPLES) else null
            var autoBufferPos = 0

            fun openSession(lang: String) {
                activeLang = lang
                val ptr = modelPtrFor(lang)
                sessionPtr = TinyAsrNative.nativeSessionNew(
                    modelsPtr = ptr,
                    lang = lang,
                    beam = mode.beam,
                    lowCpu = mode.lowCpu,
                )
                _state.update {
                    it.copy(detectedLanguage = lang, isDetectingLanguage = false)
                }
            }

            try {
                if (!useAuto) {
                    openSession(requestedLang.code)
                }

                val minBufBytes = AudioRecord.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                ).coerceAtLeast(CHUNK_SAMPLES * 2)
                val bufferBytes = maxOf(minBufBytes * 2, CHUNK_SAMPLES * 4)

                recorder = createAudioRecord(bufferBytes)
                if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                    throw IllegalStateException("Microphone could not be initialized")
                }

                val shortBuf = ShortArray(CHUNK_SAMPLES)
                val floatBuf = FloatArray(CHUNK_SAMPLES)
                var smoothedLevel = 0f

                recorder.startRecording()
                if (recorder.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                    throw IllegalStateException("Microphone failed to start recording")
                }

                while (isRecording.get()) {
                    val read = recorder.read(shortBuf, 0, shortBuf.size)
                    if (read <= 0) {
                        if (read < 0) {
                            Log.w(TAG, "AudioRecord.read returned $read")
                            break
                        }
                        continue
                    }

                    var sumSq = 0.0
                    for (i in 0 until read) {
                        val v = shortBuf[i] / 32768f
                        floatBuf[i] = v
                        sumSq += v * v
                    }
                    val rms = sqrt(sumSq / read).toFloat()
                    val targetLevel = (rms * 5.2f).coerceIn(0f, 1f)
                    smoothedLevel = smoothedLevel * 0.65f + targetLevel * 0.35f

                    if (sessionPtr == 0L && autoBuffer != null) {
                        val copyLen = minOf(read, autoBuffer.size - autoBufferPos)
                        System.arraycopy(floatBuf, 0, autoBuffer, autoBufferPos, copyLen)
                        autoBufferPos += copyLen
                        _state.update { it.copy(audioLevel = smoothedLevel) }

                        if (autoBufferPos >= LID_LIVE_SAMPLES) {
                            val detected = detectLanguageCode(autoBuffer, autoBufferPos)
                            openSession(detected)
                            val events = TinyAsrNative.nativeSessionPush(sessionPtr, autoBuffer, autoBufferPos)
                            assembler.applyEventsJson(events)
                            _state.update {
                                it.copy(
                                    committedText = polishIfAssamese(assembler.finalizedText(), activeLang, polishOpts),
                                    partialText = polishIfAssamese(assembler.partialText(), activeLang, polishOpts),
                                    partialNeedsSpace = assembler.needsSpaceBeforePartial(),
                                    audioLevel = smoothedLevel,
                                )
                            }
                        }
                        continue
                    }

                    val events = TinyAsrNative.nativeSessionPush(sessionPtr, floatBuf, read)
                    assembler.applyEventsJson(events)

                    _state.update {
                        it.copy(
                            committedText = polishIfAssamese(assembler.finalizedText(), activeLang, polishOpts),
                            partialText = polishIfAssamese(assembler.partialText(), activeLang, polishOpts),
                            partialNeedsSpace = assembler.needsSpaceBeforePartial(),
                            audioLevel = smoothedLevel,
                        )
                    }
                }

                _state.update { it.copy(phase = EnginePhase.FINALIZING, audioLevel = 0f) }

                // If user stopped before 2.4 s in Auto mode, detect on what we captured and push it all now.
                if (sessionPtr == 0L && autoBuffer != null && autoBufferPos > 0) {
                    val detected = detectLanguageCode(autoBuffer, autoBufferPos)
                    openSession(detected)
                    val events = TinyAsrNative.nativeSessionPush(sessionPtr, autoBuffer, autoBufferPos)
                    assembler.applyEventsJson(events)
                }

                val finalPolished = if (sessionPtr != 0L) {
                    val finalEvents = TinyAsrNative.nativeSessionFinish(sessionPtr)
                    assembler.applyEventsJson(finalEvents)
                    assembler.clearPartial()
                    polishIfAssamese(assembler.finalizedText(), activeLang, polishOpts)
                } else {
                    baseText
                }

                val elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(0L)

                _state.update {
                    it.copy(
                        phase = EnginePhase.READY,
                        committedText = finalPolished,
                        partialText = "",
                        partialNeedsSpace = false,
                        isDetectingLanguage = false,
                        audioLevel = 0f,
                        lastSource = TranscriptSource.MIC,
                        lastDurationMs = elapsedMs,
                        completedSession = if (!freshSession && finalPolished.isNotBlank()) {
                            CompletedSessionEvent(
                                text = finalPolished,
                                source = TranscriptSource.MIC,
                                titleHint = null,
                                durationMs = elapsedMs,
                                srtContent = null,
                            )
                        } else {
                            null
                        },
                    )
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Listening session error", t)
                _state.update {
                    it.copy(
                        phase = if (asModelsPtr != 0L) EnginePhase.READY else EnginePhase.ERROR,
                        partialText = "",
                        partialNeedsSpace = false,
                        isDetectingLanguage = false,
                        audioLevel = 0f,
                        errorMessage = t.message ?: t.javaClass.simpleName,
                    )
                }
            } finally {
                isRecording.set(false)
                try {
                    recorder?.stop()
                } catch (_: Throwable) {
                }
                try {
                    recorder?.release()
                } catch (_: Throwable) {
                }
                if (sessionPtr != 0L) {
                    TinyAsrNative.nativeSessionFree(sessionPtr)
                }
                workerThread = null
            }
        }
    }

    fun stopListening() {
        if (!isRecording.compareAndSet(true, false)) return
        _state.update { it.copy(phase = EnginePhase.FINALIZING, audioLevel = 0f) }
    }

    fun transcribeAudioUri(uri: Uri, displayName: String) {
        val currentPhase = _state.value.phase
        if (currentPhase == EnginePhase.INITIALIZING ||
            currentPhase == EnginePhase.EXTRACTING ||
            currentPhase == EnginePhase.LOADING
        ) {
            pendingFileRequest = uri to displayName
            return
        }
        if (currentPhase != EnginePhase.READY) return
        if (asModelsPtr == 0L) return

        val mode = _state.value.decodingMode
        val polishOpts = _state.value.polishOptions
        val requestedLang = _state.value.recognitionLanguage
        val useAuto = requestedLang == RecognitionLanguage.AUTO &&
            packManager.state.value.hasEnglishPack &&
            packManager.state.value.hasTinyLid
        cancelFileFlag.set(false)

        _state.update {
            it.copy(
                phase = EnginePhase.TRANSCRIBING_FILE,
                activeFileName = displayName,
                fileProgress = 0f,
                committedText = "",
                partialText = "",
                partialNeedsSpace = false,
                detectedLanguage = if (useAuto) null else requestedLang.code,
                isDetectingLanguage = useAuto,
                lastSource = TranscriptSource.FILE,
                lastSrtContent = null,
                lastDurationMs = 0L,
                errorMessage = null,
            )
        }

        workerThread = thread(name = "TinyAsrFile", isDaemon = true) {
            TinyAsrNative.nativePinBigCores()
            var filePtr = 0L
            var activeLang = if (useAuto) ASSAMESE_LANG_CODE else requestedLang.code
            val allWords = mutableListOf<WordToken>()
            var knownDurationMs = 0L
            var totalSamples = 0L

            val autoBuffer = if (useAuto) FloatArray(LID_FILE_SAMPLES) else null
            var autoBufferPos = 0

            fun drainReady() {
                while (!cancelFileFlag.get() && filePtr != 0L) {
                    val json = TinyAsrNative.nativeFileNext(filePtr) ?: break
                    val words = parseWordArray(json)
                    if (words.isNotEmpty()) {
                        allWords.addAll(words)
                        val text = polishIfAssamese(
                            TranscriptAssembler.renderWords(allWords),
                            activeLang,
                            polishOpts,
                        )
                        val prog = TinyAsrNative.nativeFileProgress(filePtr).coerceIn(0f, 0.99f)
                        _state.update {
                            it.copy(
                                committedText = text,
                                fileProgress = maxOf(it.fileProgress, prog),
                            )
                        }
                    }
                }
            }

            fun openFile(lang: String) {
                activeLang = lang
                val ptr = modelPtrFor(lang)
                filePtr = TinyAsrNative.nativeFileNew(
                    modelsPtr = ptr,
                    lang = lang,
                    beam = mode.beam,
                )
                _state.update {
                    it.copy(detectedLanguage = lang, isDetectingLanguage = false)
                }
            }

            try {
                if (!useAuto) {
                    openFile(requestedLang.code)
                }

                AudioFileDecoder.decodeTo16kMono(
                    context = appContext,
                    uri = uri,
                    onDurationKnown = { ms -> knownDurationMs = ms },
                ) { chunk, count ->
                    if (cancelFileFlag.get()) {
                        throw CancelledException()
                    }
                    totalSamples += count

                    if (filePtr == 0L && autoBuffer != null) {
                        val copyLen = minOf(count, autoBuffer.size - autoBufferPos)
                        System.arraycopy(chunk, 0, autoBuffer, autoBufferPos, copyLen)
                        autoBufferPos += copyLen
                        if (autoBufferPos >= autoBuffer.size) {
                            val detected = detectLanguageCode(autoBuffer, autoBufferPos)
                            openFile(detected)
                            TinyAsrNative.nativeFilePush(filePtr, autoBuffer, autoBufferPos)
                            if (count > copyLen) {
                                val rem = chunk.copyOfRange(copyLen, count)
                                TinyAsrNative.nativeFilePush(filePtr, rem, rem.size)
                            }
                            drainReady()
                        }
                    } else {
                        TinyAsrNative.nativeFilePush(filePtr, chunk, count)
                        drainReady()
                    }

                    if (knownDurationMs > 0L) {
                        val decodedMs = (totalSamples * 1000L) / SAMPLE_RATE
                        val decodeRatio = (decodedMs.toFloat() / knownDurationMs.toFloat()).coerceIn(0f, 0.95f)
                        _state.update { it.copy(fileProgress = maxOf(it.fileProgress, decodeRatio * 0.8f)) }
                    }
                }

                if (cancelFileFlag.get()) {
                    throw CancelledException()
                }

                if (filePtr == 0L && autoBuffer != null && autoBufferPos > 0) {
                    val detected = detectLanguageCode(autoBuffer, autoBufferPos)
                    openFile(detected)
                    TinyAsrNative.nativeFilePush(filePtr, autoBuffer, autoBufferPos)
                }

                if (filePtr != 0L) {
                    TinyAsrNative.nativeFileFinish(filePtr)
                    drainReady()
                }

                val durationMs = if (knownDurationMs > 0L) {
                    knownDurationMs
                } else {
                    (totalSamples * 1000L) / SAMPLE_RATE
                }
                val finalText = polishIfAssamese(
                    TranscriptAssembler.renderWords(allWords),
                    activeLang,
                    polishOpts,
                )
                val srt = SubtitleExporter.toSrt(allWords) { s ->
                    polishIfAssamese(s, activeLang, polishOpts)
                }

                _state.update {
                    it.copy(
                        phase = EnginePhase.READY,
                        committedText = finalText,
                        partialText = "",
                        isDetectingLanguage = false,
                        activeFileName = null,
                        fileProgress = 1f,
                        lastSource = TranscriptSource.FILE,
                        lastDurationMs = durationMs,
                        lastSrtContent = srt.ifBlank { null },
                        completedSession = if (finalText.isNotBlank()) {
                            CompletedSessionEvent(
                                text = finalText,
                                source = TranscriptSource.FILE,
                                titleHint = displayName.substringBeforeLast('.').ifBlank { displayName },
                                durationMs = durationMs,
                                srtContent = srt.ifBlank { null },
                            )
                        } else {
                            null
                        },
                    )
                }
            } catch (_: CancelledException) {
                _state.update {
                    it.copy(
                        phase = EnginePhase.READY,
                        isDetectingLanguage = false,
                        activeFileName = null,
                        fileProgress = 0f,
                    )
                }
            } catch (t: Throwable) {
                Log.e(TAG, "File transcription error", t)
                _state.update {
                    it.copy(
                        phase = if (asModelsPtr != 0L) EnginePhase.READY else EnginePhase.ERROR,
                        isDetectingLanguage = false,
                        activeFileName = null,
                        fileProgress = 0f,
                        errorMessage = t.message ?: t.javaClass.simpleName,
                    )
                }
            } finally {
                cancelFileFlag.set(false)
                if (filePtr != 0L) {
                    TinyAsrNative.nativeFileFree(filePtr)
                }
                workerThread = null
            }
        }
    }

    fun cancelFileTranscription() {
        cancelFileFlag.set(true)
    }

    fun release() {
        stopListening()
        cancelFileTranscription()
        workerThread?.let { t ->
            try {
                t.join(1500)
            } catch (_: InterruptedException) {
            }
        }
        synchronized(modelLock) {
            if (asModelsPtr != 0L) {
                TinyAsrNative.nativeFreeModels(asModelsPtr)
                asModelsPtr = 0L
            }
            if (enModelsPtr != 0L) {
                TinyAsrNative.nativeFreeModels(enModelsPtr)
                enModelsPtr = 0L
            }
            if (lidPtr != 0L) {
                TinyAsrNative.nativeLidFree(lidPtr)
                lidPtr = 0L
            }
        }
    }

    private fun parseWordArray(json: String): List<WordToken> {
        if (json.isBlank() || json == "[]") return emptyList()
        val arr = JSONArray(json)
        val out = ArrayList<WordToken>(arr.length())
        for (i in 0 until arr.length()) {
            val w = arr.optJSONObject(i) ?: continue
            val text = w.optString("text")
            if (text.isEmpty()) continue
            out.add(
                WordToken(
                    text = text,
                    start = w.optDouble("start", 0.0),
                    end = w.optDouble("end", 0.0),
                    join = w.optBoolean("join", false),
                )
            )
        }
        return out
    }

    @SuppressLint("MissingPermission")
    private fun createAudioRecord(bufferBytes: Int): AudioRecord {
        val preferred = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            bufferBytes,
        )
        if (preferred.state == AudioRecord.STATE_INITIALIZED) {
            return preferred
        }
        preferred.release()
        return AudioRecord(
            MediaRecorder.AudioSource.MIC,
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            bufferBytes,
        )
    }

    private class CancelledException : Exception()

    companion object {
        private const val TAG = "AssameseSpeechEngine"
        const val ASSAMESE_LANG_CODE = "as"
        const val ENGLISH_LANG_CODE = "en"
        private const val SAMPLE_RATE = 16_000
        private const val CHUNK_SAMPLES = 1_280
        // Buffer first 2.4 s of live mic audio (or up to 12 s of a file) for tinylid Auto mode.
        private const val LID_LIVE_SAMPLES = 38_400
        private const val LID_FILE_SAMPLES = 192_000
    }
}
