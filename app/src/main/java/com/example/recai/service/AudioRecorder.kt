package com.example.recai.service

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AudioRecorder @Inject constructor() {
    private var audioRecord: AudioRecord? = null
    private var recordingJob: Job? = null
    private val recorderScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val _isRecordingFlow = MutableStateFlow(false)
    val isRecordingFlow: StateFlow<Boolean> = _isRecordingFlow.asStateFlow()

    private val _amplitudeFlow = MutableStateFlow(0)
    val amplitudeFlow: StateFlow<Int> = _amplitudeFlow.asStateFlow()

    /** Liczba bajtow PCM zapisanych w ostatnim nagraniu - zrodlo prawdy dla czasu trwania. */
    @Volatile
    private var lastRecordedBytes: Long = 0L

    companion object {
        private const val TAG = "AudioRecorder"
        private const val SAMPLE_RATE = 16000 // 16kHz to dobry balans dla ASR
        private const val CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO
        private const val AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT
        private const val BITS_PER_SAMPLE = 16
        private const val CHANNELS = 1
        private const val WAV_HEADER_SIZE = 44
        private const val STOP_TIMEOUT_MS = 2000L

        /** Bajtow na sekunde surowego PCM - do przeliczenia dlugosci nagrania. */
        const val BYTES_PER_SECOND = SAMPLE_RATE * CHANNELS * BITS_PER_SAMPLE / 8

        /**
         * getMinBufferSize moze zwrocic ERROR (-1) lub ERROR_BAD_VALUE (-2).
         * Bez tego zabezpieczenia ByteArray(BUFFER_SIZE) rzucalo
         * NegativeArraySizeException juz przy inicjalizacji klasy.
         */
        private val BUFFER_SIZE: Int = AudioRecord
            .getMinBufferSize(SAMPLE_RATE, CHANNEL_CONFIG, AUDIO_FORMAT)
            .let { if (it > 0) it * 2 else BYTES_PER_SECOND }
    }

    /**
     * Rozpoczyna nagrywanie do wskazanego pliku.
     *
     * @return true jesli sprzet zostal poprawnie zajety i nagrywanie ruszylo.
     *   Wczesniej metoda zwracala Unit, przez co serwis pokazywal powiadomienie
     *   "trwa nagrywanie" nawet gdy AudioRecord w ogole sie nie zainicjalizowal.
     */
    @SuppressLint("MissingPermission")
    @Synchronized
    fun startRecording(outputFile: File): Boolean {
        if (_isRecordingFlow.value) return true

        val record = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE,
                CHANNEL_CONFIG,
                AUDIO_FORMAT,
                BUFFER_SIZE
            )
        } catch (e: IllegalArgumentException) {
            Log.e(TAG, "Nie udalo sie utworzyc AudioRecord", e)
            null
        } catch (e: SecurityException) {
            // Brak RECORD_AUDIO - uprawnienie moglo zostac cofniete w trakcie dzialania.
            Log.e(TAG, "Brak uprawnienia RECORD_AUDIO", e)
            null
        }

        if (record == null || record.state != AudioRecord.STATE_INITIALIZED) {
            record?.release()
            audioRecord = null
            _isRecordingFlow.value = false
            return false
        }

        audioRecord = record
        lastRecordedBytes = 0L

        return try {
            record.startRecording()
            _isRecordingFlow.value = true
            recordingJob = recorderScope.launch {
                writeAudioDataToFile(record, outputFile)
            }
            true
        } catch (e: IllegalStateException) {
            Log.e(TAG, "startRecording() odrzucone przez system", e)
            record.release()
            audioRecord = null
            _isRecordingFlow.value = false
            false
        }
    }

    /**
     * Zatrzymuje nagrywanie i czeka az watek zapisu zakonczy prace.
     *
     * Wczesniej metoda robila cancel() + release() bez oczekiwania. Poniewaz
     * AudioRecord.read() jest blokujace i niepodatne na anulowanie coroutine,
     * watek zapisu potrafil wywolac read() na juz zwolnionym obiekcie
     * (use-after-release) albo dopisac naglowek WAV po zamknieciu pliku.
     *
     * @return liczba zapisanych bajtow PCM (0 jesli nic nie nagrano).
     */
    fun stopRecording(): Long {
        val job: Job?
        val record: AudioRecord?
        synchronized(this) {
            if (!_isRecordingFlow.value && recordingJob == null) return 0L
            // Ustawienie flagi konczy petle w writeAudioDataToFile po biezacym read().
            _isRecordingFlow.value = false
            job = recordingJob
            record = audioRecord
        }

        // Zatrzymujemy akwizycje, ale NIE zwalniamy jeszcze obiektu - trwajace
        // read() musi miec szanse wrocic zanim wywolamy release().
        try {
            if (record?.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                record.stop()
            }
        } catch (e: IllegalStateException) {
            Log.w(TAG, "stop() na AudioRecord w nieprawidlowym stanie", e)
        }

        // Czekamy na domkniecie pliku i naglowka WAV. Limit czasu chroni przed
        // zablokowaniem watku wolajacego, gdyby read() nie wrocil (martwy sprzet).
        runBlocking {
            withTimeoutOrNull(STOP_TIMEOUT_MS) { job?.join() }
                ?: Log.w(TAG, "Watek zapisu nie zakonczyl sie w ${STOP_TIMEOUT_MS}ms")
        }

        synchronized(this) {
            audioRecord?.release()
            audioRecord = null
            recordingJob = null
            _amplitudeFlow.value = 0
        }
        return lastRecordedBytes
    }

    private suspend fun writeAudioDataToFile(record: AudioRecord, file: File) {
        val buffer = ByteArray(BUFFER_SIZE)
        var totalAudioLen = 0L
        var headerWritten = false
        try {
            FileOutputStream(file).use { os ->
                // Rezerwujemy miejsce na naglowek WAV (44 bajty) - uzupelnimy go po zamknieciu strumienia.
                os.write(ByteArray(WAV_HEADER_SIZE))
                headerWritten = true

                while (_isRecordingFlow.value && currentCoroutineContext().isActive) {
                    val read = record.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        os.write(buffer, 0, read)
                        totalAudioLen += read
                        _amplitudeFlow.value = calculateAmplitude(buffer, read)
                    } else if (read < 0) {
                        // ERROR_INVALID_OPERATION / ERROR_DEAD_OBJECT - dalsze czytanie nie ma sensu.
                        Log.e(TAG, "AudioRecord.read() zwrocil blad: $read")
                        break
                    }
                }
                os.flush()
            }

            // Naglowek uzupelniamy dopiero po zamknieciu FileOutputStream, zeby
            // dwa uchwyty do tego samego pliku nie nadpisywaly sie nawzajem.
            if (totalAudioLen > 0) {
                writeWavHeader(file, totalAudioLen)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Blad zapisu nagrania", e)
        } finally {
            lastRecordedBytes = totalAudioLen
            // Plik bez probek audio to smiec - usuwamy, ale tylko gdy faktycznie nic nie zapisano.
            if (totalAudioLen == 0L && headerWritten && file.exists()) {
                file.delete()
            }
            _amplitudeFlow.value = 0
        }
    }

    private fun calculateAmplitude(buffer: ByteArray, readSize: Int): Int {
        var max = 0
        var i = 0
        while (i + 1 < readSize) {
            // Konwersja 16-bitowego PCM z little-endian
            val low = buffer[i].toInt() and 0xFF
            val high = buffer[i + 1].toInt() shl 8
            val sample = (high or low).toShort()
            val absSample = kotlin.math.abs(sample.toInt())
            if (absSample > max) max = absSample
            i += 2
        }
        return max
    }

    /**
     * Zapisuje kompletny naglowek WAV (RIFF/fmt /data) na poczatku gotowego pliku.
     */
    private fun writeWavHeader(file: File, totalAudioLen: Long) {
        val totalDataLen = totalAudioLen + WAV_HEADER_SIZE - 8
        val byteRate = SAMPLE_RATE * CHANNELS * BITS_PER_SAMPLE / 8
        val blockAlign = CHANNELS * BITS_PER_SAMPLE / 8

        val header = ByteArray(WAV_HEADER_SIZE)
        fun putAscii(offset: Int, value: String) {
            value.forEachIndexed { index, c -> header[offset + index] = c.code.toByte() }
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
        putInt(4, totalDataLen)
        putAscii(8, "WAVE")
        putAscii(12, "fmt ")
        putInt(16, 16L)                     // rozmiar sekcji fmt
        putShort(20, 1)                     // format PCM
        putShort(22, CHANNELS)
        putInt(24, SAMPLE_RATE.toLong())
        putInt(28, byteRate.toLong())
        putShort(32, blockAlign)
        putShort(34, BITS_PER_SAMPLE)
        putAscii(36, "data")
        putInt(40, totalAudioLen)

        RandomAccessFile(file, "rw").use { raf ->
            raf.seek(0)
            raf.write(header)
        }
    }
}
