package com.example.reel_reps.data

import java.io.InputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PickedTextTest {
    private fun refusal(bytes: ByteArray, max: Int = 100) =
        assertThrows(UnreadableFileException::class.java) { bytes.inputStream().readPickedText(max) }.message

    @Test
    fun aTextFileIsReadWhole() {
        assertEquals("title,č\n", "title,č\n".encodeToByteArray().inputStream().readPickedText())
        assertEquals("x".repeat(100), ByteArray(100) { 'x'.code.toByte() }.inputStream().readPickedText(100))
    }

    @Test
    fun whatIsNoTextFileIsRefused() {
        assertEquals("This file is empty.", refusal(ByteArray(0)))
        assertEquals("This file is too large to be a Hevy export.", refusal(ByteArray(101) { 'x'.code.toByte() }))
        assertEquals("This file is text in UTF-16. Only UTF-8 can be read.", refusal("\uFEFFtitle".toByteArray(Charsets.UTF_16LE)))
        assertEquals("This file is text in UTF-16. Only UTF-8 can be read.", refusal("\uFEFFtitle".toByteArray(Charsets.UTF_16BE)))
        assertEquals("This is not a text file.", refusal(byteArrayOf(0x50, 0x4b, 0xff.toByte(), 0xfe.toByte())))
    }

    @Test
    fun aFileThatDoesNotFitInMemoryIsTooLarge() {
        val endless = object : InputStream() {
            override fun read(): Int = throw OutOfMemoryError()
        }
        val refused = assertThrows(UnreadableFileException::class.java) { endless.readPickedText() }
        assertEquals("This file is too large to be a Hevy export.", refused.message)
    }
}
