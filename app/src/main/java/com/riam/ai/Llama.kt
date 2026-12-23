package com.riam.ai

fun interface TokenCallback { fun onToken(bytes: ByteArray): Boolean }

/** JNI bridge to llama.cpp. Call from one thread at a time. */
object Llama {
    init { System.loadLibrary("riam") }
    external fun load(path: ByteArray, threads: Int): Long
    external fun free(handle: Long)
    external fun generate(handle: Long, roles: Array<String>, texts: Array<ByteArray>, callback: TokenCallback): Int
}
