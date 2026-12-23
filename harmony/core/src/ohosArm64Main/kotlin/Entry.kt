@file:OptIn(
    kotlinx.cinterop.ExperimentalForeignApi::class,
    kotlin.experimental.ExperimentalNativeApi::class,
)

package org.leafnote.mobile.bridge

import kotlin.native.CName
import kotlinx.cinterop.*
import platform.posix.memcpy

private val portal = Portal()

@CName("app_request")
fun request(
    op: CPointer<ByteVar>?,
    a: CPointer<ByteVar>?,
    b: CPointer<ByteVar>?,
    n: Long,
): CPointer<ByteVar>? = runCatching {
    val response =
        portal.request(
            requireNotNull(op).toKString(),
            requireNotNull(a).toKString(),
            requireNotNull(b).toKString(),
            n,
        )
    val bytes = response.encodeToByteArray()
    val out = nativeHeap.allocArray<ByteVar>(bytes.size + 1)
    if (bytes.isNotEmpty()) bytes.usePinned { memcpy(out, it.addressOf(0), bytes.size.convert()) }
    out[bytes.size] = 0
    out
}
    .getOrNull()

@CName("app_release")
fun release(text: CPointer<ByteVar>?) {
    if (text != null) nativeHeap.free(text)
}
