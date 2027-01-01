package com.axomiya.tinyasr.asr

/**
 * Low-level JNI bridge to native/jni/tinyasr_jni.c + libtinyasr.a.
 * All native pointers are owned by [AssameseSpeechEngine] and freed on release.
 */
object TinyAsrNative {
    init {
        System.loadLibrary("tinyasr_jni")
    }

    external fun nativeVersion(): Int
    external fun nativePinBigCores(): Int

    external fun nativeLoadModels(
        asrPath: String,
        vadPath: String,
        paraPath: String?,
        threads: Int,
    ): Long

    external fun nativeFreeModels(modelsPtr: Long)
    external fun nativeChunkMs(modelsPtr: Long): Int
    external fun nativeLanguages(modelsPtr: Long): String

    external fun nativeSessionNew(
        modelsPtr: Long,
        lang: String,
        beam: Int,
        lowCpu: Boolean,
    ): Long

    external fun nativeSessionPush(
        sessionPtr: Long,
        pcm: FloatArray,
        length: Int,
    ): String

    external fun nativeSessionFinish(sessionPtr: Long): String
    external fun nativeSessionFree(sessionPtr: Long)

    // File / voice-note transcription API (constant ~2-3 MiB RAM for long audio).
    external fun nativeFileNew(modelsPtr: Long, lang: String, beam: Int): Long
    external fun nativeFilePush(filePtr: Long, pcm: FloatArray, length: Int)
    external fun nativeFileFinish(filePtr: Long)
    external fun nativeFileNext(filePtr: Long): String?
    external fun nativeFileProgress(filePtr: Long): Float
    external fun nativeFilePosition(filePtr: Long): Float
    external fun nativeFileFree(filePtr: Long)

    // Spoken language identification API (tinylid.h).
    external fun nativeLidLoad(lidPath: String, vadPath: String?, threads: Int): Long
    external fun nativeLidDetect(lidPtr: Long, pcm: FloatArray, length: Int, candidates: String): String
    external fun nativeLidFree(lidPtr: Long)
}
