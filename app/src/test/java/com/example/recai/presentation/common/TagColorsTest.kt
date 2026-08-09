package com.example.recai.presentation.common

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Testy rozbijania listy tagow. Format przechowywania (jeden napis rozdzielony
 * przecinkami) jest podatny na puste elementy i nadmiarowe spacje, a bledy tutaj
 * przekladaly sie wprost na filtrowanie biblioteki.
 */
class SplitTagsTest {

    @Test
    fun `pusta i nullowa wartosc daja pusta liste`() {
        assertEquals(emptyList<String>(), splitTags(null))
        assertEquals(emptyList<String>(), splitTags(""))
        assertEquals(emptyList<String>(), splitTags("   "))
    }

    @Test
    fun `spacje wokol nazw sa obcinane`() {
        assertEquals(listOf("Praca", "Dom"), splitTags(" Praca , Dom "))
    }

    @Test
    fun `puste elementy sa pomijane`() {
        // Powstaja po usunieciu tagu ze srodka listy.
        assertEquals(listOf("Praca", "Dom"), splitTags("Praca,,Dom,"))
    }

    @Test
    fun `pojedynczy tag bez przecinka`() {
        assertEquals(listOf("Notatka"), splitTags("Notatka"))
    }
}
