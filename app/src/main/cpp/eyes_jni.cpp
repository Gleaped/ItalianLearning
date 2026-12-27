// Minimal JNI bridge to ONNX Runtime: open a network from memory, run one block of floats through it, close it.
#include <jni.h>
#include <dlfcn.h>
#include <cstring>
#include <vector>
#include "onnxruntime_c_api.h"

namespace {

const OrtApi *ort = nullptr;
OrtEnv *ort_env = nullptr;

// An error is a value to be released; true when there was none.
bool fine(OrtStatus *status) {
    if (status == nullptr) return true;
    ort->ReleaseStatus(status);
    return false;
}

// The library's symbols carry its version, so it is looked up by name instead of linked.
bool ready() {
    if (ort_env != nullptr) return true;
    void *library = dlopen("libonnxruntime.so", RTLD_NOW);
    if (library == nullptr) return false;
    auto base = reinterpret_cast<const OrtApiBase *(*)()>(dlsym(library, "OrtGetApiBase"));
    if (base == nullptr) return false;
    ort = base()->GetApi(ORT_API_VERSION);
    return ort != nullptr && fine(ort->CreateEnv(ORT_LOGGING_LEVEL_ERROR, "eyes", &ort_env)) && ort_env != nullptr;
}

}  // namespace

extern "C" {

// Called under a lock (EyesNative.open), so the runtime is set up once.
JNIEXPORT jlong JNICALL
Java_com_gleaped_italianlearning_vision_EyesNative_init(JNIEnv *env, jclass, jbyteArray model, jint threads) {
    if (!ready()) return 0;
    OrtSessionOptions *options = nullptr;
    if (!fine(ort->CreateSessionOptions(&options))) return 0;
    OrtSession *session = nullptr;
    jbyte *bytes = env->GetByteArrayElements(model, nullptr);
    if (bytes != nullptr) {
        // One picture is read now and then: memory held back for the next run would only be in the way.
        bool ok = fine(ort->SetIntraOpNumThreads(options, threads)) && fine(ort->DisableCpuMemArena(options)) &&
                  fine(ort->CreateSessionFromArray(ort_env, bytes, env->GetArrayLength(model), options, &session));
        if (!ok) session = nullptr;
        env->ReleaseByteArrayElements(model, bytes, JNI_ABORT);
    }
    ort->ReleaseSessionOptions(options);
    return reinterpret_cast<jlong>(session);
}

JNIEXPORT void JNICALL
Java_com_gleaped_italianlearning_vision_EyesNative_free(JNIEnv *, jclass, jlong handle) {
    if (handle != 0) ort->ReleaseSession(reinterpret_cast<OrtSession *>(handle));
}

// The output, or null when it failed; its shape is written into outShape, whose length is the most it may have.
JNIEXPORT jfloatArray JNICALL
Java_com_gleaped_italianlearning_vision_EyesNative_run(
        JNIEnv *env, jclass, jlong handle, jfloatArray input, jintArray shape, jintArray outShape) {
    auto *session = reinterpret_cast<OrtSession *>(handle);
    if (session == nullptr) return nullptr;

    std::vector<jint> asked(env->GetArrayLength(shape));
    env->GetIntArrayRegion(shape, 0, static_cast<jsize>(asked.size()), asked.data());
    std::vector<int64_t> dims(asked.begin(), asked.end());

    OrtAllocator *allocator = nullptr;
    OrtMemoryInfo *memory = nullptr;
    if (!fine(ort->GetAllocatorWithDefaultOptions(&allocator))) return nullptr;
    if (!fine(ort->CreateCpuMemoryInfo(OrtArenaAllocator, OrtMemTypeDefault, &memory))) return nullptr;

    char *in_name = nullptr;
    char *out_name = nullptr;
    OrtValue *in = nullptr;
    OrtValue *out = nullptr;
    OrtTensorTypeAndShapeInfo *info = nullptr;
    jfloatArray result = nullptr;
    jfloat *data = env->GetFloatArrayElements(input, nullptr);
    if (data != nullptr) {
        const size_t bytes = static_cast<size_t>(env->GetArrayLength(input)) * sizeof(float);
        bool ok = fine(ort->CreateTensorWithDataAsOrtValue(memory, data, bytes, dims.data(), dims.size(), ONNX_TENSOR_ELEMENT_DATA_TYPE_FLOAT, &in)) &&
                  fine(ort->SessionGetInputName(session, 0, allocator, &in_name)) &&
                  fine(ort->SessionGetOutputName(session, 0, allocator, &out_name));
        if (ok) {
            const char *in_names[] = {in_name};
            const char *out_names[] = {out_name};
            const OrtValue *ins[] = {in};
            ok = fine(ort->Run(session, nullptr, in_names, ins, 1, out_names, 1, &out));
        }
        size_t rank = 0;
        size_t count = 0;
        float *numbers = nullptr;
        ok = ok && fine(ort->GetTensorTypeAndShape(out, &info)) && fine(ort->GetDimensionsCount(info, &rank)) &&
             fine(ort->GetTensorShapeElementCount(info, &count)) && fine(ort->GetTensorMutableData(out, reinterpret_cast<void **>(&numbers))) &&
             rank <= static_cast<size_t>(env->GetArrayLength(outShape));
        if (ok) {
            std::vector<int64_t> got(rank);
            if (fine(ort->GetDimensions(info, got.data(), rank))) {
                std::vector<jint> told(got.begin(), got.end());
                env->SetIntArrayRegion(outShape, 0, static_cast<jsize>(rank), told.data());
                result = env->NewFloatArray(static_cast<jsize>(count));
                if (result != nullptr) env->SetFloatArrayRegion(result, 0, static_cast<jsize>(count), numbers);
            }
        }
        env->ReleaseFloatArrayElements(input, data, JNI_ABORT);
    }
    if (info != nullptr) ort->ReleaseTensorTypeAndShapeInfo(info);
    if (out != nullptr) ort->ReleaseValue(out);
    if (in != nullptr) ort->ReleaseValue(in);
    if (in_name != nullptr) fine(ort->AllocatorFree(allocator, in_name));
    if (out_name != nullptr) fine(ort->AllocatorFree(allocator, out_name));
    ort->ReleaseMemoryInfo(memory);
    return result;
}

}  // extern "C"
