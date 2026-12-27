package com.gleaped.italianlearning.vision

import com.gleaped.italianlearning.domain.vision.Network
import com.gleaped.italianlearning.domain.vision.Numbers

/** JNI bridge to ONNX Runtime (see app/src/main/cpp/eyes_jni.cpp). Loaded lazily, so that on a phone without the library only the photos are missing. */
internal object EyesNative {
    val available: Boolean by lazy {
        try {
            System.loadLibrary("onnxruntime")
            System.loadLibrary("italiano_eyes")
            true
        } catch (_: UnsatisfiedLinkError) {
            false
        }
    }

    /** A network ready to run, or null when it cannot be opened. */
    @Synchronized
    fun open(model: ByteArray, threads: Int): OpenNetwork? = init(model, threads).takeIf { it != 0L }?.let(::OpenNetwork)

    /** Not to be used after [close], nor from two threads. */
    class OpenNetwork(private val handle: Long) : Network, AutoCloseable {
        override fun run(input: Numbers): Numbers {
            val shape = IntArray(4)
            val data = checkNotNull(run(handle, input.data, input.shape, shape)) { "The network gave nothing back" }
            return Numbers(shape, data)
        }

        override fun close() = free(handle)
    }

    @JvmStatic private external fun init(model: ByteArray, threads: Int): Long

    @JvmStatic private external fun free(handle: Long)

    @JvmStatic private external fun run(handle: Long, input: FloatArray, shape: IntArray, outShape: IntArray): FloatArray?
}
