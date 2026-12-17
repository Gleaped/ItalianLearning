// Copied unchanged from k2-fsa/sherpa-onnx v2.0.4 (sherpa-onnx/kotlin-api), Apache License 2.0.
// The JNI library reads these classes and fields by name, so they must match that version.
package com.k2fsa.sherpa.onnx

/**
 * An exported Vosk ONNX model directory. No separate tokens file is needed.
 * On Android, copy the directory to the filesystem and create the recognizer
 * without an AssetManager.
 */
data class KaldiModelConfig(
    var modelDir: String = "",
)
