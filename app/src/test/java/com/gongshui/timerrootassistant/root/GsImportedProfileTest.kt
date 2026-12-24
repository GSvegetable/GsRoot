package com.gongshui.timerrootassistant.root

import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The imported-profile reader is the one place that parses bytes the user
 * picked, so every rejection has to be tested: a profile that names another
 * chain, another version, or a path outside its directory must never be used.
 */
class GsImportedProfileTest {

    private fun profileBytes(
        release: String,
        magic: Int = 0x0D000721,
        version: Int = 2,
        frontend: Int = 1,
        backend: Int = 1,
    ): ByteArray {
        val name = release.toByteArray(Charsets.UTF_8)
        val bytes = ByteArray(16 + name.size + 2)
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        buffer.putInt(magic)
        buffer.putShort(version.toShort())
        buffer.putShort(frontend.toShort())
        buffer.putShort(backend.toShort())
        buffer.putShort(0) // route
        buffer.putShort(name.size.toShort())
        buffer.putShort(0)
        buffer.put(name)
        buffer.putShort(0) // section count
        return bytes
    }

    @Test
    fun readsTheReleaseAndTheChainFromAValidProfile() {
        val release = "6.6.89-android15-8-g000000000000-ab00000000-4k"
        val head = GsImportedProfile.header(profileBytes(release))
        assertEquals(release, head?.release)
        assertTrue(head!!.usable)
    }

    @Test
    fun refusesAShortFileOrAForeignMagicOrVersion() {
        assertNull(GsImportedProfile.header(ByteArray(8)))
        assertNull(GsImportedProfile.header(profileBytes("6.6.89-android15-8-g0-ab0", magic = 0x12345678)))
        assertNull(GsImportedProfile.header(profileBytes("6.6.89-android15-8-g0-ab0", version = 3)))
    }

    @Test
    fun aProfileOfAnotherChainIsNotUsable() {
        val otherFrontend = GsImportedProfile.header(profileBytes("6.6.89-android15-8-g0-ab0", frontend = 2))
        assertFalse(otherFrontend!!.usable)
        val otherBackend = GsImportedProfile.header(profileBytes("6.6.89-android15-8-g0-ab0", backend = 2))
        assertFalse(otherBackend!!.usable)
    }

    @Test
    fun refusesAReleaseThatCouldWalkOutOfTheDirectory() {
        assertNull(GsImportedProfile.header(profileBytes("../escape")))
        assertNull(GsImportedProfile.header(profileBytes("with space")))
        assertNull(GsImportedProfile.header(profileBytes("a/b")))
    }

    @Test
    fun refusesAReleaseThatRunsPastTheEndOfTheFile() {
        val bytes = profileBytes("6.6.89-android15-8-g0-ab0")
        assertNull(GsImportedProfile.header(bytes.copyOf(16 + 4)))
    }
}
