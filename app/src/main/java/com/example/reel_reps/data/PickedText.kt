package com.example.reel_reps.data

import android.content.ContentResolver
import android.net.Uri
import android.util.Log
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The biggest file that is read, in bytes: many times ten years of training. */
const val MAX_PICKED_BYTES = 20 * 1024 * 1024

/** [message] says in plain words why a picked file cannot be used. */
class UnreadableFileException(override val message: String) : Exception(message)

/**
 * The text of a file that was picked with the system's file picker, read once and off the main
 * thread. No copy of it and no permission to it is kept. Throws only [UnreadableFileException].
 */
suspend fun ContentResolver.readPickedText(uri: Uri): String = withContext(Dispatchers.IO) {
    try {
        val stream = openInputStream(uri) ?: throw UnreadableFileException(NOT_OPENED)
        stream.use { it.readPickedText() }
    } catch (e: CancellationException) {
        throw e
    } catch (e: UnreadableFileException) {
        throw e
    } catch (e: Exception) {
        // The file belongs to another app, which may fail in any way it likes.
        Log.w("ReelReps", "Could not read the picked file", e)
        throw UnreadableFileException(NOT_OPENED)
    }
}

/** Counts what it reads, because the size that a provider gives for a file may be missing or wrong. */
internal fun InputStream.readPickedText(maxBytes: Int = MAX_PICKED_BYTES): String = try {
    val bytes = readNBytes(maxBytes + 1)
    if (bytes.isEmpty()) throw UnreadableFileException("This file is empty.")
    if (bytes.size > maxBytes) throw UnreadableFileException(TOO_LARGE)
    if (bytes.isUtf16()) throw UnreadableFileException("This file is text in UTF-16. Only UTF-8 can be read.")
    // Unlike decodeToString(), this does not put a sign of its own in place of what it cannot read.
    Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
} catch (_: CharacterCodingException) {
    throw UnreadableFileException("This is not a text file.")
} catch (_: OutOfMemoryError) {
    throw UnreadableFileException(TOO_LARGE)
}

/** By the mark that such a file begins with. */
private fun ByteArray.isUtf16(): Boolean =
    size >= 2 && (this[0].toInt() and 0xff shl 8 or (this[1].toInt() and 0xff)).let { it == 0xfeff || it == 0xfffe }

internal const val TOO_LARGE = "This file is too large to be a Hevy export."

private const val NOT_OPENED = "This file could not be opened."
