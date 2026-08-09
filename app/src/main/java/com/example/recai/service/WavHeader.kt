package com.example.recai.service

/**
 * Budowanie naglowka WAV (RIFF / fmt / data) dla surowego PCM.
 *
 * Wydzielone z [AudioRecorder], zeby dalo sie to przetestowac bez sprzetu.
 * Poprzednia implementacja mieszala pojecia: parametr nazwany "byteRate"
 * przyjmowal w rzeczywistosci liczbe bitow na probke, przez co kazda zmiana
 * formatu latwo psula naglowek.
 */
object WavHeader {

    const val SIZE_BYTES = 44

    fun build(
        totalAudioBytes: Long,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int
    ): ByteArray {
        val header = ByteArray(SIZE_BYTES)
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = channels * bitsPerSample / 8
        // Pole RIFF size to rozmiar calego pliku minus 8 bajtow ("RIFF" + to pole).
        val riffSize = totalAudioBytes + SIZE_BYTES - 8

        fun putAscii(offset: Int, value: String) {
            value.forEachIndexed { i, c -> header[offset + i] = c.code.toByte() }
        }

        fun putInt(offset: Int, value: Long) {
            header[offset] = (value and 0xff).toByte()
            header[offset + 1] = (value shr 8 and 0xff).toByte()
            header[offset + 2] = (value shr 16 and 0xff).toByte()
            header[offset + 3] = (value shr 24 and 0xff).toByte()
        }

        fun putShort(offset: Int, value: Int) {
            header[offset] = (value and 0xff).toByte()
            header[offset + 1] = (value shr 8 and 0xff).toByte()
        }

        putAscii(0, "RIFF")
        putInt(4, riffSize)
        putAscii(8, "WAVE")
        putAscii(12, "fmt ")
        putInt(16, 16L)   // rozmiar sekcji fmt dla PCM
        putShort(20, 1)   // kod formatu: PCM
        putShort(22, channels)
        putInt(24, sampleRate.toLong())
        putInt(28, byteRate.toLong())
        putShort(32, blockAlign)
        putShort(34, bitsPerSample)
        putAscii(36, "data")
        putInt(40, totalAudioBytes)
        return header
    }
}
