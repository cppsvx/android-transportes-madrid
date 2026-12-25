package com.vxmad.transport.core.data.feed

import java.io.FilterInputStream
import java.io.InputStream

/** Calls [checkActive] before each block it reads. It throws if the work was cancelled. */
internal class CancellableInputStream(input: InputStream, private val checkActive: () -> Unit) :
    FilterInputStream(input) {
    override fun read(b: ByteArray, off: Int, len: Int): Int {
        checkActive()
        return super.read(b, off, len)
    }
}
