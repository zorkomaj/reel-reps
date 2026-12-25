package com.example.reel_reps.data

import android.net.Uri
import java.io.File
import java.io.FileNotFoundException
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

/** With files of the app's own, which have no provider: the system's picker is not part of this. */
class SystemDocumentsTest {
    private val documents = SystemDocuments(targetContext().contentResolver)
    private val file = File(targetContext().cacheDir, "documents-test.txt")

    @After
    fun tidyUp() {
        file.delete()
    }

    @Test
    fun writingReplacesWhatWasThere() {
        file.writeText("a much longer text")
        documents.openToWrite(Uri.fromFile(file)).use { it.write("short".toByteArray()) }
        assertEquals("short", documents.openToRead(Uri.fromFile(file)).use { it.readBytes().decodeToString() })
    }

    @Test
    fun whatIsNotThereIsAnErrorOrUnknown() {
        val gone = Uri.fromFile(File(targetContext().cacheDir, "not there"))
        assertThrows(FileNotFoundException::class.java) { documents.openToRead(gone) }
        val nobodys = Uri.parse("content://nobody.at.all/1")
        assertThrows(FileNotFoundException::class.java) { documents.openToWrite(nobodys) }
        assertEquals(null, documents.nameOf(nobodys))
        assertEquals(null, documents.sizeOf(nobodys))
        assertFalse(documents.delete(nobodys))
    }
}
