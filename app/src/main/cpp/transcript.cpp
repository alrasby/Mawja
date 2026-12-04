#include <jni.h>
#include <string>
#include <vector>
#include "whisper.h"

extern "C" JNIEXPORT jlong JNICALL
Java_com_mawja_player_transcript_WhisperNative_open(JNIEnv *env, jobject, jstring path) {
    const char *model = env->GetStringUTFChars(path, nullptr);
    if (!model) return 0;
    auto params = whisper_context_default_params();
    params.use_gpu = false;
    auto *context = whisper_init_from_file_with_params(model, params);
    env->ReleaseStringUTFChars(path, model);
    return reinterpret_cast<jlong>(context);
}

extern "C" JNIEXPORT void JNICALL
Java_com_mawja_player_transcript_WhisperNative_close(JNIEnv *, jobject, jlong handle) {
    whisper_free(reinterpret_cast<whisper_context *>(handle));
}

extern "C" JNIEXPORT jobjectArray JNICALL
Java_com_mawja_player_transcript_WhisperNative_decode(
        JNIEnv *env, jobject, jlong handle, jfloatArray pcm, jstring language) {
    auto *context = reinterpret_cast<whisper_context *>(handle);
    const jsize count = env->GetArrayLength(pcm);
    std::vector<float> samples(count);
    env->GetFloatArrayRegion(pcm, 0, count, samples.data());
    if (env->ExceptionCheck()) return nullptr;

    const char *languageTag = env->GetStringUTFChars(language, nullptr);
    if (!languageTag) return nullptr;
    auto params = whisper_full_default_params(WHISPER_SAMPLING_GREEDY);
    params.language = languageTag;
    params.n_threads = 2;
    params.no_context = true;
    params.print_progress = false;
    params.print_realtime = false;
    params.print_timestamps = false;
    params.print_special = false;
    const int status = whisper_full(context, params, samples.data(), count);
    env->ReleaseStringUTFChars(language, languageTag);
    if (status != 0) return nullptr;

    const int segmentCount = whisper_full_n_segments(context);
    jclass byteArrayClass = env->FindClass("[B");
    if (!byteArrayClass) return nullptr;
    jobjectArray output = env->NewObjectArray(segmentCount, byteArrayClass, nullptr);
    if (!output) return nullptr;
    for (int i = 0; i < segmentCount; ++i) {
        const std::string row = std::to_string(whisper_full_get_segment_t0(context, i) * 10)
                + '\t' + whisper_full_get_segment_text(context, i);
        auto bytes = env->NewByteArray(static_cast<jsize>(row.size()));
        if (!bytes) return nullptr;
        env->SetByteArrayRegion(bytes, 0, static_cast<jsize>(row.size()),
                                reinterpret_cast<const jbyte *>(row.data()));
        env->SetObjectArrayElement(output, i, bytes);
        env->DeleteLocalRef(bytes);
        if (env->ExceptionCheck()) return nullptr;
    }
    return output;
}
