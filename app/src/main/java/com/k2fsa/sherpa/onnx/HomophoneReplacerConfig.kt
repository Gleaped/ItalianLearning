// Copied unchanged from k2-fsa/sherpa-onnx v2.0.4 (sherpa-onnx/kotlin-api), Apache License 2.0.
// The JNI library reads these classes and fields by name, so they must match that version.
package com.k2fsa.sherpa.onnx

data class HomophoneReplacerConfig(
    var dictDir: String = "", // unused
    var lexicon: String = "",
    var ruleFsts: String = "",
)
