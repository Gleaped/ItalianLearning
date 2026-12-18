// Copied unchanged from k2-fsa/sherpa-onnx v2.0.4 (sherpa-onnx/kotlin-api), Apache License 2.0.
// The JNI library reads these classes and fields by name, so they must match that version.
package com.k2fsa.sherpa.onnx

data class QnnConfig(
    var backendLib: String = "",
    var contextBinary: String = "",
    var systemLib: String = "",
    var htpPerfMode: Boolean = false,
)
