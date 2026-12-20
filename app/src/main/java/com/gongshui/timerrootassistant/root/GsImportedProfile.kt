package com.gongshui.timerrootassistant.root

import android.content.Context
import java.io.File

/**
 * A kernel profile the user brought with them.
 *
 * The app ships a profile for every kernel the upstream chain knows.  A device
 * whose kernel the upstream has not published yet can still be rooted when the
 * user brings the offsets themselves: the profile is the same small binary and
 * the chain reads it the same way.
 *
 * The kernel a profile belongs to is read from the file itself, so a profile
 * can never be used on a kernel it was not taken from.  That is the same
 * guarantee the bundled profiles carry, and it is the one that keeps a wrong
 * set of offsets away from the kernel.
 */
object GsImportedProfile {

    /** The magic of the binary profile the chain reads. */
    private const val MAGIC = 0x0D000721

    /** The only profile version the chain understands. */
    private const val VERSION = 2

    /** The frontend and the backend this app's chain runs. */
    private const val FRONTEND_APP = 1
    private const val BACKEND_APP = 1

    /** The size of the profile header. */
    private const val HEADER_SIZE = 16

    /** The directory the profiles are kept in. */
    private const val DIRECTORY = "kernel_profiles"

    /** What a profile says about itself. */
    data class Header(
        val release: String,
        val frontend: Int,
        val backend: Int,
    ) {
        /** Whether this app's chain can drive the profile. */
        val usable: Boolean get() = frontend == FRONTEND_APP && backend == BACKEND_APP
    }

    /** One profile the user brought. */
    data class Imported(
        val release: String,
        val file: File,
    )

    /**
     * A kernel release is a file name here, so only the characters a kernel
     * release is made of are allowed.  The name of a profile comes from a file
     * the user picked, and the name of a kernel comes from the device: neither
     * may walk out of the directory they belong in.
     */
    private val SAFE_NAME = Regex("[A-Za-z0-9._-]+")

    /** Reads the header of a profile, or null when the bytes are not one. */
    fun header(bytes: ByteArray): Header? {
        if (bytes.size < HEADER_SIZE) return null
        if (readInt(bytes, 0) != MAGIC) return null
        if (readShort(bytes, 4) != VERSION) return null
        val length = readShort(bytes, 12)
        if (HEADER_SIZE + length > bytes.size) return null
        val release = String(bytes, HEADER_SIZE, length, Charsets.UTF_8)
        if (!SAFE_NAME.matches(release)) return null
        return Header(release, readShort(bytes, 6), readShort(bytes, 8))
    }

    private fun readShort(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xFF) or ((bytes[offset + 1].toInt() and 0xFF) shl 8)

    private fun readInt(bytes: ByteArray, offset: Int): Int =
        readShort(bytes, offset) or (readShort(bytes, offset + 2) shl 16)

    /** Where the imported profiles are kept. */
    fun directory(context: Context): File =
        File(context.filesDir, DIRECTORY).apply { mkdirs() }

    /**
     * Stores a profile the user brought.
     *
     * The file is named after the kernel the profile names, so the profile for
     * a kernel is found the same way whether it was bundled or imported.
     */
    fun store(context: Context, bytes: ByteArray): Imported? {
        val head = header(bytes) ?: return null
        if (!head.usable) return null
        val file = File(directory(context), "${head.release}.bin")
        file.writeBytes(bytes)
        return Imported(head.release, file)
    }

    /** The profile the user brought for a kernel, when there is one. */
    fun forKernel(context: Context, kernel: String): Imported? {
        val name = kernel.trim()
        if (!SAFE_NAME.matches(name)) return null
        val file = File(directory(context), "$name.bin")
        if (!file.isFile) return null
        val bytes = file.readBytes()
        val head = header(bytes) ?: return null
        if (head.release != name || !head.usable) return null
        return Imported(head.release, file)
    }

    /** Every profile the user brought. */
    fun all(context: Context): List<Imported> {
        val files = directory(context).listFiles() ?: return emptyList()
        return files
            .filter { it.isFile && it.name.endsWith(".bin") }
            .mapNotNull { file ->
                val head = header(file.readBytes()) ?: return@mapNotNull null
                if (!head.usable) return@mapNotNull null
                Imported(head.release, file)
            }
            .sortedBy { it.release }
    }

    /** Removes a profile the user brought. */
    fun remove(context: Context, release: String) {
        if (!SAFE_NAME.matches(release)) return
        File(directory(context), "$release.bin").delete()
    }
}
