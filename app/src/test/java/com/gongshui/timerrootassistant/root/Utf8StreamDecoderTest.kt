package com.gongshui.timerrootassistant.root

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Utf8StreamDecoderTest {

    @Test
    fun splitMultiByteCharacterIsHeldUntilComplete() {
        val decoder = Utf8StreamDecoder()
        val bytes = "root 中".toByteArray(Charsets.UTF_8)
        val first = decoder.decode(bytes.copyOfRange(0, bytes.size - 1))
        assertEquals("root ", first)
        val second = decoder.decode(bytes.copyOfRange(bytes.size - 1, bytes.size))
        assertEquals("中", second)
        assertEquals("", decoder.flush())
    }

    @Test
    fun malformedBytesAreReplacedAndDoNotLeakIntoTheNextChunk() {
        val decoder = Utf8StreamDecoder()
        val first = decoder.decode(byteArrayOf(0x61, 0xFF.toByte(), 0x62))
        assertTrue(first.contains("a"))
        assertTrue(first.contains("b"))
        assertEquals("ok", decoder.decode("ok".toByteArray(Charsets.UTF_8)))
    }

    @Test
    fun flushReleasesAHeldPartialCharacterInsteadOfDroppingIt() {
        val decoder = Utf8StreamDecoder()
        val bytes = "中".toByteArray(Charsets.UTF_8)
        assertEquals("", decoder.decode(bytes.copyOfRange(0, 1)))
        assertTrue(decoder.flush().isNotEmpty())
        assertEquals("", decoder.flush())
    }
}
