package com.tclpro.remote

import org.junit.Assert.assertEquals
import org.junit.Test

class AdbTextTest {
    @Test fun inputTextHandlesEmptyPlainAndSpaces() {
        assertEquals("", escapeInputText(""))
        assertEquals("Hola123", escapeInputText("Hola123"))
        assertEquals("%sHola%smundo%s%s", escapeInputText(" Hola mundo  "))
    }

    @Test fun inputTextOnlyConvertsSpaces_restIsProtectedByShQuote() {
        // input text no interpreta barras: los metacaracteres los neutraliza shQuote, no escapeInputText.
        assertEquals("hola%s\"TV\"%s'ok';&", escapeInputText("hola \"TV\" 'ok';&"))
        assertEquals("\\", escapeInputText("\\"))
        assertEquals("'it'\\''s%sok!'", shQuote(escapeInputText("it's ok!")))
    }

    @Test fun safePackageNamesRejectShellMetacharacters() {
        assertEquals(true, isSafePkg("com.netflix.ninja"))
        assertEquals(true, isSafePkg("tv.pluto.android"))
        assertEquals(false, isSafePkg(""))
        assertEquals(false, isSafePkg("com.x; pm uninstall --user 0 com.tcl.tv"))
        assertEquals(false, isSafePkg("a b"))
        assertEquals(false, isSafePkg("\$(reboot)"))
        assertEquals(false, isSafePkg("a".repeat(256)))
    }

    @Test fun shellQuoteWrapsEmptyAndPreservesSpacesAndOperators() {
        assertEquals("''", shQuote(""))
        assertEquals("'hola mundo'", shQuote("hola mundo"))
        assertEquals("'a; b & \"c\"'", shQuote("a; b & \"c\""))
        assertEquals("'a\nb\\c'", shQuote("a\nb\\c"))
    }

    @Test fun shellQuoteEscapesSingleQuotesIncludingConsecutiveOnes() {
        assertEquals("'it'\\''s'", shQuote("it's"))
        assertEquals("''\\'''\\'''", shQuote("''"))
    }
}
