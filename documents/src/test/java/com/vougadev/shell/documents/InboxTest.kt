package com.vougadev.shell.documents

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InboxTest {

    @Test
    fun aNameKeepsNoPathNorControlCharacters() {
        assertEquals("contrat.pdf", Inbox.cleanName("/storage/emulated/0/Download/contrat.pdf", "x"))
        assertEquals("a b.pdf", Inbox.cleanName("..\\a\u0000 b.pdf", "x"))
        assertEquals("document-1", Inbox.cleanName("  \n ", "document-1"))
        assertEquals("document-1", Inbox.cleanName(null, "document-1"))
        assertEquals(200, Inbox.cleanName("n".repeat(500), "x").length)
    }

    @Test
    fun aFileOverTheLimitIsRefusedWholeNeverCut() {
        val bytes = ByteArray(200_000) { it.toByte() }
        assertArrayEquals(bytes, Inbox.readAtMost(bytes.inputStream(), 200_000))
        assertNull(Inbox.readAtMost(bytes.inputStream(), 199_999))
    }
}
