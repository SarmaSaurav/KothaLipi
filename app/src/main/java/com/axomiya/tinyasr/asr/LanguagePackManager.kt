package com.axomiya.tinyasr.asr

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.GZIPInputStream

enum class RecognitionLanguage(val code: String) {
    ASSAMESE("as"),
    ENGLISH("en"),
    AUTO("auto");

    companion object {
        fun fromCode(code: String?): RecognitionLanguage = when (code) {
            ENGLISH.code -> ENGLISH
            AUTO.code -> AUTO
            else -> ASSAMESE
        }
    }
}

data class LanguagePacksState(
    val hasEnglishPack: Boolean = false,
    val englishBytes: Long = 0L,
    val hasTinyLid: Boolean = false,
    val tinyLidBytes: Long = 0L,
    val isImporting: Boolean = false,
    val importMessage: String? = null,
)

/**
 * Manages optional offline language packs inside `filesDir/models/` without requiring
 * the `INTERNET` permission. Users can download official Apache 2.0 TinyASR files via
 * their browser and import `.tzf` / `.tzf.gz` or `tinylid.bin` / `tinylid.bin.gz` locally.
 */
class LanguagePackManager(private val context: Context) {
    private val _state = MutableStateFlow(LanguagePacksState())
    val state: StateFlow<LanguagePacksState> = _state.asStateFlow()

    private val modelsDir: File
        get() = File(context.filesDir, "models").apply { mkdirs() }

    val englishModelFile: File
        get() = File(modelsDir, ENGLISH_PACK_FILE)

    val tinyLidModelFile: File
        get() = File(modelsDir, TINYLID_PACK_FILE)

    val vadModelFile: File
        get() = File(modelsDir, "silero_vad.onnx")

    val paraModelFile: File
        get() = File(modelsDir, "tinypar.tpar")

    init {
        refresh()
    }

    fun refresh() {
        val en = englishModelFile
        val lid = tinyLidModelFile
        _state.value = _state.value.copy(
            hasEnglishPack = en.exists() && en.length() > 1_000_000L,
            englishBytes = if (en.exists()) en.length() else 0L,
            hasTinyLid = lid.exists() && lid.length() > 100_000L,
            tinyLidBytes = if (lid.exists()) lid.length() else 0L,
        )
    }

    /**
     * Imports an English `.tzf` or `.tzf.gz` pack, auto-decompressing gzip if needed,
     * and validates via `tinyasr_load_file` that it actually contains language code `"en"`.
     */
    fun importEnglishPack(uri: Uri): Result<Unit> {
        _state.value = _state.value.copy(isImporting = true, importMessage = null)
        val tmp = File(modelsDir, "$ENGLISH_PACK_FILE.tmp")
        var testPtr = 0L
        return try {
            copyMaybeGunzip(uri, tmp)
            if (tmp.length() < 1_000_000L) {
                throw IllegalArgumentException("File is too small to be a TinyASR model pack")
            }
            val vadPath = vadModelFile.takeIf { it.exists() }?.absolutePath
                ?: throw IllegalStateException("Base VAD model not ready yet")
            testPtr = TinyAsrNative.nativeLoadModels(tmp.absolutePath, vadPath, null, 1)
            val langs = TinyAsrNative.nativeLanguages(testPtr)
                .split(',')
                .map { it.trim().lowercase() }
            if ("en" !in langs) {
                throw IllegalArgumentException("This pack does not include English (en). Found: ${langs.joinToString()}")
            }
            TinyAsrNative.nativeFreeModels(testPtr)
            testPtr = 0L

            if (englishModelFile.exists()) englishModelFile.delete()
            if (!tmp.renameTo(englishModelFile)) {
                throw IllegalStateException("Could not save English pack")
            }
            refresh()
            _state.value = _state.value.copy(isImporting = false, importMessage = "OK")
            Result.success(Unit)
        } catch (t: Throwable) {
            if (testPtr != 0L) TinyAsrNative.nativeFreeModels(testPtr)
            tmp.delete()
            refresh()
            _state.value = _state.value.copy(isImporting = false, importMessage = t.message)
            Result.failure(t)
        }
    }

    /**
     * Imports `tinylid.bin` or `tinylid.bin.gz`, auto-decompressing gzip if needed,
     * and validates it via `nativeLidLoad`.
     */
    fun importTinyLid(uri: Uri): Result<Unit> {
        _state.value = _state.value.copy(isImporting = true, importMessage = null)
        val tmp = File(modelsDir, "$TINYLID_PACK_FILE.tmp")
        var testPtr = 0L
        return try {
            copyMaybeGunzip(uri, tmp)
            if (tmp.length() < 100_000L) {
                throw IllegalArgumentException("File is too small to be a tinylid model")
            }
            testPtr = TinyAsrNative.nativeLidLoad(tmp.absolutePath, null, 1)
            TinyAsrNative.nativeLidFree(testPtr)
            testPtr = 0L

            if (tinyLidModelFile.exists()) tinyLidModelFile.delete()
            if (!tmp.renameTo(tinyLidModelFile)) {
                throw IllegalStateException("Could not save tinylid model")
            }
            refresh()
            _state.value = _state.value.copy(isImporting = false, importMessage = "OK")
            Result.success(Unit)
        } catch (t: Throwable) {
            if (testPtr != 0L) TinyAsrNative.nativeLidFree(testPtr)
            tmp.delete()
            refresh()
            _state.value = _state.value.copy(isImporting = false, importMessage = t.message)
            Result.failure(t)
        }
    }

    fun removeEnglishPack() {
        englishModelFile.delete()
        refresh()
    }

    fun removeTinyLid() {
        tinyLidModelFile.delete()
        refresh()
    }

    private fun copyMaybeGunzip(uri: Uri, dest: File) {
        context.contentResolver.openInputStream(uri)?.use { raw ->
            val buffered = BufferedInputStream(raw, 64 * 1024)
            buffered.mark(2)
            val b0 = buffered.read()
            val b1 = buffered.read()
            buffered.reset()
            val isGzip = (b0 == 0x1F && b1 == 0x8B)
            val stream = if (isGzip) GZIPInputStream(buffered, 64 * 1024) else buffered
            stream.use { input ->
                BufferedOutputStream(FileOutputStream(dest), 64 * 1024).use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        out.write(buf, 0, read)
                    }
                    out.flush()
                }
            }
        } ?: throw IllegalArgumentException("Cannot open selected file")
    }

    companion object {
        const val ENGLISH_PACK_FILE = "english.tzf"
        const val TINYLID_PACK_FILE = "tinylid.bin"

        // Direct Hugging Face links (opened in user's browser — KothaLipi keeps zero INTERNET permission).
        const val ENGLISH_DOWNLOAD_URL =
            "https://huggingface.co/TelegramMessenger/TinyASR/resolve/main/models/en-ru-uk.tzf.gz"
        const val TINYLID_DOWNLOAD_URL =
            "https://huggingface.co/TelegramMessenger/TinyASR/resolve/main/models/tinylid.bin.gz"
    }
}
