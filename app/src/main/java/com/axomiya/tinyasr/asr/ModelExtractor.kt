package com.axomiya.tinyasr.asr

import android.content.Context
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream

data class ModelPaths(
    val asrPath: String,
    val vadPath: String,
    val paraPath: String?,
)

/**
 * Copies the bundled TinyASR Assamese model files once into [Context.getFilesDir]
 * so `tinyasr_load_file` can stream tensors directly from disk without doubling RAM usage.
 *
 * Note: Android's `aapt2` strips `.gz` from compressed assets in `assets/models/` and stores the
 * uncompressed filenames deflated inside the APK, so we open the stripped paths directly.
 */
object ModelExtractor {
    const val ASR_PACK_NAME = "gu-bn-pa-si-or-as.tzf"
    private const val STAMP_FILE = ".extracted_v1"

    private data class AssetSpec(
        val assetPath: String,
        val outputName: String,
        val approxRawBytes: Long,
        val required: Boolean,
    )

    private val specs = listOf(
        AssetSpec("models/gu-bn-pa-si-or-as.tzf", ASR_PACK_NAME, 42_788_832L, true),
        AssetSpec("models/silero_vad.onnx", "silero_vad.onnx", 2_204_103L, true),
        AssetSpec("models/tinypar.tpar", "tinypar.tpar", 809_036L, false),
    )

    fun ensureExtracted(context: Context, onProgress: (Float) -> Unit): ModelPaths {
        val dir = File(context.filesDir, "models")
        if (!dir.exists() && !dir.mkdirs()) {
            throw IllegalStateException("Cannot create models directory: ${dir.absolutePath}")
        }

        val stamp = File(dir, STAMP_FILE)
        val alreadyReady = stamp.exists() && specs.filter { it.required }.all {
            val f = File(dir, it.outputName)
            f.exists() && f.length() > 100_000L
        }
        if (alreadyReady) {
            onProgress(1f)
            return pathsFor(dir)
        }

        val totalApprox = specs.sumOf { it.approxRawBytes }.coerceAtLeast(1L)
        var writtenTotal = 0L
        val buffer = ByteArray(64 * 1024)

        for (spec in specs) {
            val outFile = File(dir, spec.outputName)
            val tmpFile = File(dir, "${spec.outputName}.tmp")
            try {
                context.assets.open(spec.assetPath).use { raw ->
                    BufferedInputStream(raw, 64 * 1024).use { input ->
                        BufferedOutputStream(FileOutputStream(tmpFile), 64 * 1024).use { out ->
                            while (true) {
                                val read = input.read(buffer)
                                if (read <= 0) break
                                out.write(buffer, 0, read)
                                writtenTotal += read
                                onProgress((writtenTotal.toFloat() / totalApprox).coerceIn(0f, 0.99f))
                            }
                            out.flush()
                        }
                    }
                }
                if (outFile.exists()) outFile.delete()
                if (!tmpFile.renameTo(outFile)) {
                    throw IllegalStateException("Failed to finalize ${outFile.name}")
                }
            } catch (e: Exception) {
                tmpFile.delete()
                if (spec.required) throw e
            }
        }

        stamp.writeText("ok\n")
        onProgress(1f)
        return pathsFor(dir)
    }

    private fun pathsFor(dir: File): ModelPaths {
        val para = File(dir, "tinypar.tpar")
        return ModelPaths(
            asrPath = File(dir, ASR_PACK_NAME).absolutePath,
            vadPath = File(dir, "silero_vad.onnx").absolutePath,
            paraPath = para.takeIf { it.exists() && it.length() > 1024L }?.absolutePath,
        )
    }
}
