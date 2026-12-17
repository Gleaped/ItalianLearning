// Minimal JNI bridge to whisper.cpp: load a model, transcribe 16 kHz mono float PCM, free.
#include <jni.h>
#include <string>
#include <thread>
#include <algorithm>
#include "whisper.h"

extern "C" {

JNIEXPORT jlong JNICALL
Java_com_gleaped_italianlearning_speech_WhisperNative_init(JNIEnv *env, jclass, jstring path) {
    const char *c_path = env->GetStringUTFChars(path, nullptr);
    struct whisper_context_params cparams = whisper_context_default_params();
    cparams.use_gpu = false;
    // Flash attention cuts the encoder's memory traffic, which is what limits a phone CPU.
    cparams.flash_attn = true;
    struct whisper_context *ctx = whisper_init_from_file_with_params(c_path, cparams);
    env->ReleaseStringUTFChars(path, c_path);
    return reinterpret_cast<jlong>(ctx);
}

JNIEXPORT void JNICALL
Java_com_gleaped_italianlearning_speech_WhisperNative_free(JNIEnv *, jclass, jlong handle) {
    auto *ctx = reinterpret_cast<struct whisper_context *>(handle);
    if (ctx != nullptr) whisper_free(ctx);
}

JNIEXPORT jstring JNICALL
Java_com_gleaped_italianlearning_speech_WhisperNative_transcribe(
        JNIEnv *env, jclass, jlong handle, jfloatArray samples, jstring language, jint threads,
        jint audio_ctx, jstring prompt) {
    auto *ctx = reinterpret_cast<struct whisper_context *>(handle);
    if (ctx == nullptr) return env->NewStringUTF("");

    const jsize n = env->GetArrayLength(samples);
    jfloat *data = env->GetFloatArrayElements(samples, nullptr);
    const char *lang = env->GetStringUTFChars(language, nullptr);
    const char *c_prompt = prompt != nullptr ? env->GetStringUTFChars(prompt, nullptr) : nullptr;

    whisper_full_params params = whisper_full_default_params(WHISPER_SAMPLING_GREEDY);
    params.print_realtime = false;
    params.print_progress = false;
    params.print_timestamps = false;
    params.print_special = false;
    params.translate = false;
    params.language = lang;
    params.detect_language = false;
    params.no_timestamps = true;
    // Answers are a sentence or two, so one segment and no carried-over context.
    params.single_segment = true;
    params.no_context = true;
    // Whisper always encodes a 30 s window (1500 frames, 20 ms each). A short answer only needs its own
    // length plus a margin, which makes the encoder several times faster. 0 keeps the full window.
    params.audio_ctx = std::max(0, (int) audio_ctx);
    // Re-decoding at higher temperatures when a pass looks unsure can multiply the time on short
    // learner answers; one greedy pass is enough here.
    params.temperature_inc = 0.0f;
    params.suppress_nst = true;
    params.initial_prompt = (c_prompt != nullptr && c_prompt[0] != '\0') ? c_prompt : nullptr;
    params.n_threads = std::max(1, (int) threads);

    std::string text;
    if (whisper_full(ctx, params, data, n) == 0) {
        const int segments = whisper_full_n_segments(ctx);
        for (int i = 0; i < segments; i++) {
            text += whisper_full_get_segment_text(ctx, i);
        }
    }

    env->ReleaseStringUTFChars(language, lang);
    if (c_prompt != nullptr) env->ReleaseStringUTFChars(prompt, c_prompt);
    env->ReleaseFloatArrayElements(samples, data, JNI_ABORT);
    return env->NewStringUTF(text.c_str());
}

}
