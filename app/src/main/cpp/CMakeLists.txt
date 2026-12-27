cmake_minimum_required(VERSION 3.22.1)
project(italiano_whisper LANGUAGES C CXX)

include(FetchContent)

# whisper.cpp (MIT) is fetched at configure time, pinned to a release tag.
set(WHISPER_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(WHISPER_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(WHISPER_BUILD_SERVER OFF CACHE BOOL "" FORCE)
set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)
set(GGML_OPENMP OFF CACHE BOOL "" FORCE)
set(GGML_NATIVE OFF CACHE BOOL "" FORCE)
# Without this ggml is built for plain ARMv8.0 and does fp16 and int8 maths the slow way. Every
# Cortex-A55/A75 or newer core (Realme 7's Helio G95: 2x A76 + 6x A55) has dot-product and fp16
# vector instructions, which roughly double to triple Whisper's speed. WhisperNative checks the CPU
# before loading the library, so an older ARMv8.0 phone falls back to Android's recogniser.
set(GGML_CPU_ARM_ARCH "armv8.2-a+dotprod+fp16" CACHE STRING "" FORCE)

FetchContent_Declare(
    whispercpp
    URL https://github.com/ggml-org/whisper.cpp/archive/refs/tags/v1.9.6.tar.gz
)
FetchContent_MakeAvailable(whispercpp)

add_library(italiano_whisper SHARED whisper_jni.cpp)
target_include_directories(italiano_whisper PRIVATE ${whispercpp_SOURCE_DIR}/include ${whispercpp_SOURCE_DIR}/ggml/include)
target_compile_options(italiano_whisper PRIVATE -O3)
# Android 15+ devices may use 16 KB memory pages.
target_link_options(italiano_whisper PRIVATE -Wl,-z,max-page-size=16384)
target_link_libraries(italiano_whisper PRIVATE whisper log)

# "Che c'è scritto?" runs two small networks on ONNX Runtime (MIT), whose library sherpa-onnx already brings
# (see fetchSherpaOnnx in build.gradle.kts). Only its C header is needed here: the library is opened at run time.
set(ORT_HEADER_DIR ${CMAKE_CURRENT_BINARY_DIR}/onnxruntime)
file(DOWNLOAD
    https://raw.githubusercontent.com/microsoft/onnxruntime/v1.17.3/include/onnxruntime/core/session/onnxruntime_c_api.h
    ${ORT_HEADER_DIR}/onnxruntime_c_api.h
    EXPECTED_HASH SHA256=7e47eb78563da119f740dc0ddfda96800e779e0bcbd169a9a49e9c10746c4cd5
)
add_library(italiano_eyes SHARED eyes_jni.cpp)
target_include_directories(italiano_eyes PRIVATE ${ORT_HEADER_DIR})
target_compile_options(italiano_eyes PRIVATE -O2)
target_link_options(italiano_eyes PRIVATE -Wl,-z,max-page-size=16384)
target_link_libraries(italiano_eyes PRIVATE dl)
