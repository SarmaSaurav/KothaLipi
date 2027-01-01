#define _GNU_SOURCE
#include <jni.h>
#include <sched.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>
#include <android/log.h>
#include "tinyasr.h"
#include "tinylid.h"

#define LOG_TAG "TinyAsrJni"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

static double monotonic_seconds(void) {
    struct timespec ts;
    clock_gettime(CLOCK_MONOTONIC, &ts);
    return (double)ts.tv_sec + (double)ts.tv_nsec * 1e-9;
}

/* Pin the calling thread to the phone's big/prime CPU cores (per tinyasr.h). */
static int pin_to_big_cores(void) {
    int cap[CPU_SETSIZE];
    int n = 0;
    int max_cap = 0;
    int big = 0;

    for (; n < CPU_SETSIZE; n++) {
        char path[64];
        snprintf(path, sizeof(path), "/sys/devices/system/cpu/cpu%d/cpu_capacity", n);
        FILE *f = fopen(path, "r");
        if (f == NULL) {
            break;
        }
        if (fscanf(f, "%d", &cap[n]) != 1) {
            cap[n] = 0;
        }
        fclose(f);
        if (cap[n] > max_cap) {
            max_cap = cap[n];
        }
    }
    if (max_cap <= 0 || n <= 1) {
        return 0;
    }

    cpu_set_t set;
    CPU_ZERO(&set);
    for (int i = 0; i < n; i++) {
        if (cap[i] * 10 >= max_cap * 8) {
            CPU_SET(i, &set);
            big++;
        }
    }
    if (big > 0 && big < n) {
        if (sched_setaffinity(0, sizeof(set), &set) != 0) {
            return 0;
        }
        LOGI("Pinned recognition thread to %d big core(s) out of %d", big, n);
        return big;
    }
    return n > 4 ? 4 : n;
}

static void throw_runtime(JNIEnv *env, const char *msg) {
    jclass cls = (*env)->FindClass(env, "java/lang/RuntimeException");
    if (cls != NULL) {
        (*env)->ThrowNew(env, cls, msg ? msg : "TinyASR native error");
    }
}

/* Helper to safely construct a jstring from UTF-8 bytes (handles Assamese BMP safely via Modified UTF-8 fallback? No: use java.lang.String UTF-8 ctor for strict RFC-3629 UTF-8!). */
static jstring new_utf8_string(JNIEnv *env, const char *utf8) {
    if (utf8 == NULL) {
        return (*env)->NewStringUTF(env, "[]");
    }
    size_t len = strlen(utf8);
    jbyteArray bytes = (*env)->NewByteArray(env, (jsize)len);
    if (bytes == NULL) {
        return NULL;
    }
    if (len > 0) {
        (*env)->SetByteArrayRegion(env, bytes, 0, (jsize)len, (const jbyte *)utf8);
    }
    jclass str_cls = (*env)->FindClass(env, "java/lang/String");
    jmethodID ctor = (*env)->GetMethodID(env, str_cls, "<init>", "([BLjava/lang/String;)V");
    jstring charset = (*env)->NewStringUTF(env, "UTF-8");
    jstring result = (jstring)(*env)->NewObject(env, str_cls, ctor, bytes, charset);
    (*env)->DeleteLocalRef(env, charset);
    (*env)->DeleteLocalRef(env, str_cls);
    (*env)->DeleteLocalRef(env, bytes);
    return result;
}

JNIEXPORT jint JNICALL
Java_com_axomiya_tinyasr_asr_TinyAsrNative_nativeVersion(JNIEnv *env, jclass clazz) {
    (void)env;
    (void)clazz;
    return (jint)tinyasr_version();
}

JNIEXPORT jint JNICALL
Java_com_axomiya_tinyasr_asr_TinyAsrNative_nativePinBigCores(JNIEnv *env, jclass clazz) {
    (void)env;
    (void)clazz;
    return (jint)pin_to_big_cores();
}

JNIEXPORT jlong JNICALL
Java_com_axomiya_tinyasr_asr_TinyAsrNative_nativeLoadModels(
    JNIEnv *env,
    jclass clazz,
    jstring asr_path_j,
    jstring vad_path_j,
    jstring para_path_j,
    jint threads
) {
    (void)clazz;
    const char *asr_path = (*env)->GetStringUTFChars(env, asr_path_j, NULL);
    const char *vad_path = (*env)->GetStringUTFChars(env, vad_path_j, NULL);
    const char *para_path = para_path_j != NULL ? (*env)->GetStringUTFChars(env, para_path_j, NULL) : NULL;

    char err[512];
    err[0] = '\0';
    tinyasr_models *m = tinyasr_load_file(asr_path, vad_path, err, sizeof(err));

    (*env)->ReleaseStringUTFChars(env, asr_path_j, asr_path);
    (*env)->ReleaseStringUTFChars(env, vad_path_j, vad_path);

    if (m == NULL) {
        if (para_path != NULL) {
            (*env)->ReleaseStringUTFChars(env, para_path_j, para_path);
        }
        LOGE("tinyasr_load_file failed: %s", err);
        throw_runtime(env, err[0] ? err : "Failed to load TinyASR models");
        return 0;
    }

    if (para_path != NULL && para_path[0] != '\0') {
        char perr[512];
        perr[0] = '\0';
        if (tinyasr_set_para_file(m, para_path, perr, sizeof(perr)) != 1) {
            LOGE("tinyasr_set_para_file warning (continuing without tinypar): %s", perr);
        } else {
            LOGI("Loaded tinypar paragraph formatter");
        }
    }
    if (para_path != NULL) {
        (*env)->ReleaseStringUTFChars(env, para_path_j, para_path);
    }

    int use_threads = (int)threads;
    if (use_threads <= 0) {
        int big = pin_to_big_cores();
        use_threads = big > 0 ? big : 2;
        if (use_threads > 4) use_threads = 4;
    }
    tinyasr_set_threads(m, (uint32_t)use_threads);
    LOGI("TinyASR v%u loaded (chunk=%u ms, threads=%d, langs=%u)",
         tinyasr_version(), tinyasr_chunk_ms(m), use_threads, tinyasr_lang_count(m));

    return (jlong)(intptr_t)m;
}

JNIEXPORT void JNICALL
Java_com_axomiya_tinyasr_asr_TinyAsrNative_nativeFreeModels(JNIEnv *env, jclass clazz, jlong models_ptr) {
    (void)env;
    (void)clazz;
    tinyasr_models *m = (tinyasr_models *)(intptr_t)models_ptr;
    if (m != NULL) {
        tinyasr_free(m);
    }
}

JNIEXPORT jint JNICALL
Java_com_axomiya_tinyasr_asr_TinyAsrNative_nativeChunkMs(JNIEnv *env, jclass clazz, jlong models_ptr) {
    (void)env;
    (void)clazz;
    const tinyasr_models *m = (const tinyasr_models *)(intptr_t)models_ptr;
    return (jint)tinyasr_chunk_ms(m);
}

JNIEXPORT jstring JNICALL
Java_com_axomiya_tinyasr_asr_TinyAsrNative_nativeLanguages(JNIEnv *env, jclass clazz, jlong models_ptr) {
    (void)clazz;
    const tinyasr_models *m = (const tinyasr_models *)(intptr_t)models_ptr;
    uint32_t count = tinyasr_lang_count(m);
    char buf[512];
    size_t pos = 0;
    buf[0] = '\0';
    for (uint32_t i = 0; i < count; i++) {
        const char *code = tinyasr_lang(m, i);
        if (!code) continue;
        size_t len = strlen(code);
        if (pos + len + 2 >= sizeof(buf)) break;
        if (pos > 0) buf[pos++] = ',';
        memcpy(buf + pos, code, len);
        pos += len;
        buf[pos] = '\0';
    }
    return new_utf8_string(env, buf);
}

JNIEXPORT jlong JNICALL
Java_com_axomiya_tinyasr_asr_TinyAsrNative_nativeSessionNew(
    JNIEnv *env,
    jclass clazz,
    jlong models_ptr,
    jstring lang_j,
    jint beam,
    jboolean low_cpu
) {
    (void)clazz;
    const tinyasr_models *m = (const tinyasr_models *)(intptr_t)models_ptr;
    if (m == NULL) {
        throw_runtime(env, "TinyASR models not loaded");
        return 0;
    }
    const char *lang = (*env)->GetStringUTFChars(env, lang_j, NULL);
    char err[512];
    err[0] = '\0';
    tinyasr_session *s = tinyasr_session_new(
        m,
        lang,
        monotonic_seconds,
        (uint32_t)(beam > 0 ? beam : 4),
        low_cpu ? 1 : 0,
        err,
        sizeof(err)
    );
    (*env)->ReleaseStringUTFChars(env, lang_j, lang);
    if (s == NULL) {
        LOGE("tinyasr_session_new failed: %s", err);
        throw_runtime(env, err[0] ? err : "Failed to start TinyASR session");
        return 0;
    }
    return (jlong)(intptr_t)s;
}

JNIEXPORT jstring JNICALL
Java_com_axomiya_tinyasr_asr_TinyAsrNative_nativeSessionPush(
    JNIEnv *env,
    jclass clazz,
    jlong session_ptr,
    jfloatArray pcm_j,
    jint length
) {
    (void)clazz;
    tinyasr_session *s = (tinyasr_session *)(intptr_t)session_ptr;
    if (s == NULL || pcm_j == NULL || length <= 0) {
        return new_utf8_string(env, "[]");
    }
    jfloat *pcm = (*env)->GetFloatArrayElements(env, pcm_j, NULL);
    if (pcm == NULL) {
        return new_utf8_string(env, "[]");
    }
    const char *json = tinyasr_session_push(s, (const float *)pcm, (size_t)length);
    (*env)->ReleaseFloatArrayElements(env, pcm_j, pcm, JNI_ABORT);
    return new_utf8_string(env, json);
}

JNIEXPORT jstring JNICALL
Java_com_axomiya_tinyasr_asr_TinyAsrNative_nativeSessionFinish(
    JNIEnv *env,
    jclass clazz,
    jlong session_ptr
) {
    (void)clazz;
    tinyasr_session *s = (tinyasr_session *)(intptr_t)session_ptr;
    if (s == NULL) {
        return new_utf8_string(env, "[]");
    }
    const char *json = tinyasr_session_finish(s);
    return new_utf8_string(env, json);
}

JNIEXPORT void JNICALL
Java_com_axomiya_tinyasr_asr_TinyAsrNative_nativeSessionFree(JNIEnv *env, jclass clazz, jlong session_ptr) {
    (void)env;
    (void)clazz;
    tinyasr_session *s = (tinyasr_session *)(intptr_t)session_ptr;
    if (s != NULL) {
        tinyasr_session_free(s);
    }
}

/* ---- Recorded audio file transcription API (tinyasr_file_*) ---- */

JNIEXPORT jlong JNICALL
Java_com_axomiya_tinyasr_asr_TinyAsrNative_nativeFileNew(
    JNIEnv *env,
    jclass clazz,
    jlong models_ptr,
    jstring lang_j,
    jint beam
) {
    (void)clazz;
    const tinyasr_models *m = (const tinyasr_models *)(intptr_t)models_ptr;
    if (m == NULL) {
        throw_runtime(env, "TinyASR models not loaded");
        return 0;
    }
    const char *lang = (*env)->GetStringUTFChars(env, lang_j, NULL);
    char err[512];
    err[0] = '\0';
    tinyasr_file *f = tinyasr_file_new(m, lang, (uint32_t)(beam > 0 ? beam : 4), err, sizeof(err));
    (*env)->ReleaseStringUTFChars(env, lang_j, lang);
    if (f == NULL) {
        LOGE("tinyasr_file_new failed: %s", err);
        throw_runtime(env, err[0] ? err : "Failed to start file transcription");
        return 0;
    }
    return (jlong)(intptr_t)f;
}

JNIEXPORT void JNICALL
Java_com_axomiya_tinyasr_asr_TinyAsrNative_nativeFilePush(
    JNIEnv *env,
    jclass clazz,
    jlong file_ptr,
    jfloatArray pcm_j,
    jint length
) {
    (void)clazz;
    tinyasr_file *f = (tinyasr_file *)(intptr_t)file_ptr;
    if (f == NULL || pcm_j == NULL || length <= 0) {
        return;
    }
    jfloat *pcm = (*env)->GetFloatArrayElements(env, pcm_j, NULL);
    if (pcm == NULL) {
        return;
    }
    tinyasr_file_push(f, (const float *)pcm, (size_t)length);
    (*env)->ReleaseFloatArrayElements(env, pcm_j, pcm, JNI_ABORT);
}

JNIEXPORT void JNICALL
Java_com_axomiya_tinyasr_asr_TinyAsrNative_nativeFileFinish(JNIEnv *env, jclass clazz, jlong file_ptr) {
    (void)env;
    (void)clazz;
    tinyasr_file *f = (tinyasr_file *)(intptr_t)file_ptr;
    if (f != NULL) {
        tinyasr_file_finish(f);
    }
}

JNIEXPORT jstring JNICALL
Java_com_axomiya_tinyasr_asr_TinyAsrNative_nativeFileNext(JNIEnv *env, jclass clazz, jlong file_ptr) {
    (void)clazz;
    tinyasr_file *f = (tinyasr_file *)(intptr_t)file_ptr;
    if (f == NULL) {
        return NULL;
    }
    const char *json = tinyasr_file_next(f);
    if (json == NULL) {
        return NULL;
    }
    return new_utf8_string(env, json);
}

JNIEXPORT jfloat JNICALL
Java_com_axomiya_tinyasr_asr_TinyAsrNative_nativeFileProgress(JNIEnv *env, jclass clazz, jlong file_ptr) {
    (void)env;
    (void)clazz;
    const tinyasr_file *f = (const tinyasr_file *)(intptr_t)file_ptr;
    return (jfloat)tinyasr_file_progress(f);
}

JNIEXPORT jfloat JNICALL
Java_com_axomiya_tinyasr_asr_TinyAsrNative_nativeFilePosition(JNIEnv *env, jclass clazz, jlong file_ptr) {
    (void)env;
    (void)clazz;
    const tinyasr_file *f = (const tinyasr_file *)(intptr_t)file_ptr;
    return (jfloat)tinyasr_file_position(f);
}

JNIEXPORT void JNICALL
Java_com_axomiya_tinyasr_asr_TinyAsrNative_nativeFileFree(JNIEnv *env, jclass clazz, jlong file_ptr) {
    (void)env;
    (void)clazz;
    tinyasr_file *f = (tinyasr_file *)(intptr_t)file_ptr;
    if (f != NULL) {
        tinyasr_file_free(f);
    }
}

/* ---- Spoken language identification API (tinylid.h) ---- */

static uint8_t *read_entire_file(const char *path, size_t *out_len) {
    *out_len = 0;
    if (path == NULL || path[0] == '\0') return NULL;
    FILE *f = fopen(path, "rb");
    if (f == NULL) return NULL;
    if (fseek(f, 0, SEEK_END) != 0) {
        fclose(f);
        return NULL;
    }
    long sz = ftell(f);
    if (sz <= 0 || sz > 64L * 1024L * 1024L) {
        fclose(f);
        return NULL;
    }
    rewind(f);
    uint8_t *buf = (uint8_t *)malloc((size_t)sz);
    if (buf == NULL) {
        fclose(f);
        return NULL;
    }
    size_t got = fread(buf, 1, (size_t)sz, f);
    fclose(f);
    if (got != (size_t)sz) {
        free(buf);
        return NULL;
    }
    *out_len = got;
    return buf;
}

JNIEXPORT jlong JNICALL
Java_com_axomiya_tinyasr_asr_TinyAsrNative_nativeLidLoad(
    JNIEnv *env,
    jclass clazz,
    jstring lid_path_j,
    jstring vad_path_j,
    jint threads
) {
    (void)clazz;
    const char *lid_path = (*env)->GetStringUTFChars(env, lid_path_j, NULL);
    const char *vad_path = vad_path_j != NULL ? (*env)->GetStringUTFChars(env, vad_path_j, NULL) : NULL;

    size_t lid_len = 0;
    uint8_t *lid_bytes = read_entire_file(lid_path, &lid_len);
    (*env)->ReleaseStringUTFChars(env, lid_path_j, lid_path);

    if (lid_bytes == NULL) {
        if (vad_path != NULL) (*env)->ReleaseStringUTFChars(env, vad_path_j, vad_path);
        throw_runtime(env, "Cannot read tinylid model file");
        return 0;
    }

    TinylidModel *m = tinylid_load(lid_bytes, lid_len);
    free(lid_bytes);
    if (m == NULL) {
        if (vad_path != NULL) (*env)->ReleaseStringUTFChars(env, vad_path_j, vad_path);
        throw_runtime(env, "Invalid tinylid model file");
        return 0;
    }

    if (vad_path != NULL && vad_path[0] != '\0') {
        size_t vad_len = 0;
        uint8_t *vad_bytes = read_entire_file(vad_path, &vad_len);
        if (vad_bytes != NULL) {
            if (tinylid_set_vad(m, vad_bytes, vad_len) != 0) {
                LOGE("tinylid_set_vad warning: could not attach VAD");
            } else {
                LOGI("Attached Silero VAD to tinylid");
            }
            free(vad_bytes);
        }
    }
    if (vad_path != NULL) {
        (*env)->ReleaseStringUTFChars(env, vad_path_j, vad_path);
    }

    int use_threads = (int)threads;
    if (use_threads <= 0) {
        int big = pin_to_big_cores();
        use_threads = big > 0 ? big : 2;
        if (use_threads > 4) use_threads = 4;
    }
    tinylid_set_threads(m, (uint32_t)use_threads);
    LOGI("tinylid loaded (langs=%u, threads=%d)", tinylid_num_languages(m), use_threads);
    return (jlong)(intptr_t)m;
}

JNIEXPORT jstring JNICALL
Java_com_axomiya_tinyasr_asr_TinyAsrNative_nativeLidDetect(
    JNIEnv *env,
    jclass clazz,
    jlong lid_ptr,
    jfloatArray pcm_j,
    jint length,
    jstring candidates_j
) {
    (void)clazz;
    TinylidModel *m = (TinylidModel *)(intptr_t)lid_ptr;
    if (m == NULL || pcm_j == NULL || length <= 0) {
        return new_utf8_string(env, "");
    }
    jfloat *pcm = (*env)->GetFloatArrayElements(env, pcm_j, NULL);
    if (pcm == NULL) {
        return new_utf8_string(env, "");
    }
    const char *candidates = candidates_j != NULL ? (*env)->GetStringUTFChars(env, candidates_j, NULL) : "as,en";
    char lang_out[32];
    lang_out[0] = '\0';
    float prob = 0.0f;

    int32_t rc = tinylid_detect(m, (const float *)pcm, (size_t)length, candidates, lang_out, sizeof(lang_out), &prob);

    if (candidates_j != NULL) {
        (*env)->ReleaseStringUTFChars(env, candidates_j, candidates);
    }
    (*env)->ReleaseFloatArrayElements(env, pcm_j, pcm, JNI_ABORT);

    if (rc != 1 || lang_out[0] == '\0') {
        return new_utf8_string(env, "");
    }
    char out[64];
    snprintf(out, sizeof(out), "%s:%.4f", lang_out, prob);
    return new_utf8_string(env, out);
}

JNIEXPORT void JNICALL
Java_com_axomiya_tinyasr_asr_TinyAsrNative_nativeLidFree(JNIEnv *env, jclass clazz, jlong lid_ptr) {
    (void)env;
    (void)clazz;
    TinylidModel *m = (TinylidModel *)(intptr_t)lid_ptr;
    if (m != NULL) {
        tinylid_free(m);
    }
}
