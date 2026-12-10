package com.minab.smartpdf.core

import org.junit.Assert.assertEquals
import org.junit.Test

class UriRouteCodecTest {

    @Test
    fun roundTripsSafContentUrisWithEncodedCharactersAndPersianText() {
        val uris = listOf(
            "content://com.android.externalstorage.documents/document/primary%3ADownload%2Fکتاب%20ریاضی.pdf",
            "content://com.android.providers.downloads.documents/document/msf%3A1000012345",
            "file:///storage/emulated/0/Documents/Sample Paper (2026).pdf"
        )
        uris.forEach { original ->
            val token = UriRouteCodec.encode(original)
            assertEquals(original, UriRouteCodec.decode(token))
        }
    }

    @Test
    fun decode_fallsBackSafelyForPlainUri() {
        val raw = "content://example.provider/doc.pdf"
        assertEquals(raw, UriRouteCodec.decode(raw))
        assertEquals("", UriRouteCodec.decode(""))
    }
}
