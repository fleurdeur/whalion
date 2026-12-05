package com.whalion.deep

import com.whalion.deep.data.Normalizer
import org.junit.Assert.assertEquals
import org.junit.Test

class NormalizerTest {
    @Test
    fun stripsAccentsAndCase() {
        assertEquals("cafe", Normalizer.normalize("Café"))
        assertEquals("creme brulee", Normalizer.normalize("Crème Brûlée"))
    }

    @Test
    fun removesApostrophes() {
        assertEquals("dont", Normalizer.normalize("Don't"))
        assertEquals("rock n roll", Normalizer.normalize("Rock 'n' Roll"))
        assertEquals("oceans", Normalizer.normalize("Ocean\u2019s"))
    }

    @Test
    fun expandsAmpersand() {
        assertEquals("salt and pepper", Normalizer.normalize("Salt & Pepper"))
    }

    @Test
    fun stripsLeadingThe() {
        assertEquals("moon", Normalizer.normalize("The Moon"))
        assertEquals("theatre", Normalizer.normalize("Theatre"))
    }

    @Test
    fun collapsesPunctuationAndWhitespace() {
        assertEquals("whale shark", Normalizer.normalize("  whale--shark!! "))
        assertEquals("", Normalizer.normalize("   "))
    }
}
