package com.gleaped.italianlearning.speech

import com.gleaped.italianlearning.domain.speech.WhisperTuning
import java.io.File

/** JNI bridge to whisper.cpp (see app/src/main/cpp). Loaded lazily so a missing library only disables Whisper. */
internal object WhisperNative {
    val available: Boolean = cpuSupported() && try {
        System.loadLibrary("italiano_whisper")
        true
    } catch (_: UnsatisfiedLinkError) {
        false
    }

    /** The library uses ARMv8.2 instructions (see CMakeLists.txt); an older CPU would crash on them. */
    private fun cpuSupported(): Boolean =
        runCatching { WhisperTuning.cpuSupported(File("/proc/cpuinfo").readText()) }.getOrDefault(false)

    @JvmStatic external fun init(path: String): Long
    @JvmStatic external fun free(handle: Long)
    @JvmStatic external fun transcribe(
        handle: Long,
        samples: FloatArray,
        language: String,
        threads: Int,
        audioCtx: Int,
        prompt: String?,
    ): String
}
