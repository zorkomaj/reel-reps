package com.example.reel_reps.data

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.provider.OpenableColumns
import android.util.Log
import java.io.ByteArrayOutputStream
import java.io.FileNotFoundException
import java.io.InputStream
import java.io.OutputStream
import java.security.DigestOutputStream
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/** The files the owner picks in the system's picker. Every call may take long: never on the main thread. */
interface Documents {
    fun openToRead(document: Uri): InputStream

    /** What the document held before is gone. */
    fun openToWrite(document: Uri): OutputStream

    /** Null if it is not known. */
    fun nameOf(document: Uri): String?

    /** In bytes. Null if it is not known. */
    fun sizeOf(document: Uri): Long?

    /** Returns whether the document is gone. */
    fun delete(document: Uri): Boolean

    /** Gives a provider time to take in what was written. */
    suspend fun pause(millis: Long) = delay(millis)
}

class SystemDocuments(private val resolver: ContentResolver) : Documents {
    override fun openToRead(document: Uri): InputStream =
        resolver.openInputStream(document) ?: throw FileNotFoundException("The provider gave no stream")

    override fun openToWrite(document: Uri): OutputStream =
        resolver.openOutputStream(document, "wt") ?: throw FileNotFoundException("The provider gave no stream")

    override fun nameOf(document: Uri): String? = resolver.query(document, arrayOf(OpenableColumns.DISPLAY_NAME), null, null)
        ?.use { if (it.moveToFirst()) it.getString(0) else null }

    override fun sizeOf(document: Uri): Long? = resolver.query(document, arrayOf(OpenableColumns.SIZE), null, null)
        ?.use { if (it.moveToFirst() && !it.isNull(0)) it.getLong(0) else null }

    override fun delete(document: Uri): Boolean {
        val flags = resolver.query(document, arrayOf(Document.COLUMN_FLAGS), null, null)
            ?.use { if (it.moveToFirst()) it.getInt(0) else 0 } ?: 0
        return flags and Document.FLAG_SUPPORTS_DELETE != 0 && DocumentsContract.deleteDocument(resolver, document)
    }
}

/** How [store] ended. */
sealed interface Stored<out T> {
    /** [name] is null if the document does not tell it. */
    data class Done<T>(val name: String?, val value: T) : Stored<T>

    /** Everything was written without an error, but nobody knows whether the document holds it. It is still there. */
    data object Unchecked : Stored<Nothing>

    /**
     * With [fileLeft], an empty or unfinished file may still be where the owner put it. With
     * [olderLost], an older file was picked, and what it held is gone.
     */
    data class Failed(val fileLeft: Boolean, val olderLost: Boolean) : Stored<Nothing>
}

/**
 * Fills a [document] that the picker has just created with what [write] writes, reads it back to
 * see that it holds just that, and returns what [write] returns. If the writing fails or the
 * document holds something else, it is deleted where its provider allows that. A document that
 * cannot be read back is kept.
 */
suspend fun <T> Documents.store(document: Uri, write: suspend (OutputStream) -> T): Stored<T> {
    val sizeBefore = quietly { sizeOf(document) }
    var opened = false
    fun failed(): Stored.Failed {
        // A picker may also hand over an older file. One that was not opened is still whole and must stay.
        val size = if (opened) 0 else quietly { sizeOf(document) }
        return Stored.Failed(
            fileLeft = when (size) {
                0L -> quietly { delete(document) } != true
                null -> true
                else -> false
            },
            olderLost = size == 0L && sizeBefore != null && sizeBefore > 0,
        )
    }

    val value: T
    val digest = MessageDigest.getInstance(SHA_256)
    try {
        // Complete in memory first, so that the document is not touched before there is something to put in it.
        val content = ByteArrayOutputStream()
        value = write(content)
        openToWrite(document).use {
            opened = true
            content.writeTo(DigestOutputStream(it, digest))
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        if (e !is Exception && e !is OutOfMemoryError) throw e
        Log.e(TAG, "Could not write a file", e)
        return failed()
    }
    return when (holds(document, digest.digest())) {
        true -> Stored.Done(quietly { nameOf(document) }, value)
        false -> failed()
        null -> Stored.Unchecked
    }
}

/** The waits before the further looks at a document that does not hold what was written: 3 s in all. */
private val PAUSES_MS = listOf(250L, 750L, 2_000L)

/**
 * Whether [document] holds the content with this [digest], or null if that is not certain. Not every
 * provider reports a write that went wrong, and some take the content in only after it was written.
 * So one look that differs proves nothing, for example right after the provider was offline: only
 * the last two together do.
 */
private suspend fun Documents.holds(document: Uri, digest: ByteArray): Boolean? {
    var previous: Boolean? = null
    var answer = quietly { digestOf(document).contentEquals(digest) }
    for (millis in PAUSES_MS) {
        if (answer == true) break
        pause(millis)
        previous = answer
        answer = quietly { digestOf(document).contentEquals(digest) }
    }
    val holds = if (answer == false && previous != false) null else answer
    if (holds != true) Log.e(TAG, if (holds == null) "Could not check a file" else "A file is not what was written")
    return holds
}

/** Removes a [document] that the picker has created for nothing. An older file is not empty and stays. */
fun Documents.discard(document: Uri) {
    if (quietly { sizeOf(document) } == 0L && quietly { delete(document) } != true) Log.w(TAG, "An empty file is left")
}

private fun Documents.digestOf(document: Uri): ByteArray {
    val digest = MessageDigest.getInstance(SHA_256)
    openToRead(document).use { input ->
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) return digest.digest()
            digest.update(buffer, 0, count)
        }
    }
}

private fun <T> quietly(ask: () -> T): T? = try {
    ask()
} catch (e: Exception) {
    Log.w(TAG, "A document did not answer", e)
    null
} catch (e: OutOfMemoryError) {
    Log.w(TAG, "No memory to ask a document", e)
    null
}

private const val SHA_256 = "SHA-256"
private const val TAG = "ReelReps"
