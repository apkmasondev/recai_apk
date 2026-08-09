package com.example.recai.service

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Naglowek WAV byl wczesniej skladany recznie w AudioRecorder, z parametrem
 * "byteRate", ktory w rzeczywistosci przyjmowal bity na probke. Te testy
 * pilnuja, zeby kazde pole mialo poprawna wartosc i kolejnosc bajtow.
 */
class WavHeaderTest {

    private val sampleRate = 16000
    private val channels = 1
    private val bits = 16

    private fun header(audioBytes: Long): ByteBuffer =
        ByteBuffer.wrap(WavHeader.build(audioBytes, sampleRate, channels, bits))
            .order(ByteOrder.LITTLE_ENDIAN)

    @Test
    fun `naglowek ma dokladnie 44 bajty`() {
        assertEquals(44, WavHeader.build(0, sampleRate, channels, bits).size)
    }

    @Test
    fun `sygnatury RIFF WAVE fmt i data sa na wlasciwych pozycjach`() {
        val bytes = WavHeader.build(1000, sampleRate, channels, bits)
        assertArrayEquals("RIFF".toByteArray(), bytes.copyOfRange(0, 4))
        assertArrayEquals("WAVE".toByteArray(), bytes.copyOfRange(8, 12))
        assertArrayEquals("fmt ".toByteArray(), bytes.copyOfRange(12, 16))
        assertArrayEquals("data".toByteArray(), bytes.copyOfRange(36, 40))
    }

    @Test
    fun `rozmiar RIFF to dane plus 36`() {
        // RIFF size = caly plik - 8 bajtow = (44 + audio) - 8
        val audioBytes = 32_000L
        assertEquals((audioBytes + 36).toInt(), header(audioBytes).getInt(4))
    }

    @Test
    fun `rozmiar sekcji data rowna sie liczbie bajtow audio`() {
        val audioBytes = 32_000L
        assertEquals(audioBytes.toInt(), header(audioBytes).getInt(40))
    }

    @Test
    fun `parametry formatu PCM sa poprawne`() {
        val buffer = header(0)
        assertEquals("rozmiar sekcji fmt", 16, buffer.getInt(16))
        assertEquals("kod formatu PCM", 1.toShort(), buffer.getShort(20))
        assertEquals("liczba kanalow", 1.toShort(), buffer.getShort(22))
        assertEquals("czestotliwosc probkowania", 16000, buffer.getInt(24))
        // 16000 Hz * 1 kanal * 16 bitow / 8 = 32000 B/s
        assertEquals("byte rate", 32000, buffer.getInt(28))
        // 1 kanal * 16 bitow / 8 = 2 bajty na ramke
        assertEquals("block align", 2.toShort(), buffer.getShort(32))
        assertEquals("bity na probke", 16.toShort(), buffer.getShort(34))
    }

    @Test
    fun `stereo 44kHz liczy byte rate i block align niezaleznie od domyslnych stalych`() {
        val buffer = ByteBuffer.wrap(WavHeader.build(0, 44100, 2, 16)).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(44100, buffer.getInt(24))
        assertEquals(44100 * 2 * 16 / 8, buffer.getInt(28))
        assertEquals(4.toShort(), buffer.getShort(32))
    }

    @Test
    fun `zerowa dlugosc audio daje poprawny pusty naglowek`() {
        val buffer = header(0)
        assertEquals(36, buffer.getInt(4))
        assertEquals(0, buffer.getInt(40))
    }
}
