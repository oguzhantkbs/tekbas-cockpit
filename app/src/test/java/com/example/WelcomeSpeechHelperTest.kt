package com.example

import com.example.data.WelcomeSpeechHelper
import org.junit.Assert.assertEquals
import org.junit.Test

class WelcomeSpeechHelperTest {

    @Test
    fun `converts uppercase and initialed turkish names into natural spoken words`() {
        assertEquals("Hoş geldiniz, Tekbaş.", WelcomeSpeechHelper.buildWelcomePhrase("C.TEKBAŞ"))
        assertEquals("Hoş geldiniz, Tekbaş.", WelcomeSpeechHelper.buildWelcomePhrase("C. TEKBAŞ"))
        assertEquals("Hoş geldiniz, Oğuzhan.", WelcomeSpeechHelper.buildWelcomePhrase("OĞUZHAN"))
        assertEquals("Hoş geldiniz, İbrahim Işık.", WelcomeSpeechHelper.buildWelcomePhrase("İBRAHİM IŞIK"))
        assertEquals("Hoş geldiniz, Tekbaş.", WelcomeSpeechHelper.buildWelcomePhrase("T E K B A Ş"))
        assertEquals("Hoş geldiniz.", WelcomeSpeechHelper.buildWelcomePhrase("C.T."))
        assertEquals(
            "Hoş geldiniz, Tekbaş.",
            WelcomeSpeechHelper.normalizeTurkishSpeechText("Hoş geldiniz, C.TEKBAŞ.")
        )
    }
}