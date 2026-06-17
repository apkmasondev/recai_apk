package com.example.recai.service

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.RandomAccessFile
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AudioRecorder @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private var audioRecord: AudioRecord? = null
    private var recordingJob: Job? = null
    private val recorderScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private var currentOutputFile: File? = null
    
    private val _isRecordingFlow = MutableStateFlow(false)
    val isRecordingFlow: StateFlow<Boolean> = _isRecordingFlow.asStateFlow()

    private val _amplitudeFlow = MutableStateFlow(0)
    val amplitudeFlow: StateFlow<Int> = _amplitudeFlow.asStateFlow()

    companion object {
        private const val SAMPLE_RATE = 16000 // 16kHz to dobry balans dla ASR
        private const val CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO
        private const val AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT
        private val BUFFER_SIZE = AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL_CONFIG, AUDIO_FORMAT)
    }

    @SuppressLint("MissingPermission")
    @Synchronized
    fun startRecording(outputFile: File) {
        if (_isRecordingFlow.value) return
        
        currentOutputFile = outputFile
        
        audioRecord = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            SAMPLE_RATE,
            CHANNEL_CONFIG,
            AUDIO_FORMAT,
            BUFFER_SIZE
        )

        if (audioRecord?.state != AudioRecord.STATE_INITIALIZED) {
            audioRecord?.release()
            audioRecord = null
            _isRecordingFlow.value = false
            return
        }

        audioRecord?.startRecording()
        _isRecordingFlow.value = true

        recordingJob = recorderScope.launch {
            writeAudioDataToFile(outputFile)
        }
    }

    private suspend fun writeAudioDataToFile(file: File) {
        val buffer = ByteArray(BUFFER_SIZE)
        var success = false
        try {
            FileOutputStream(file).use { os ->
                // Rezerwujemy miejsce na nagłówek WAV (44 bajty)
                writeWavHeader(os, 0, 0, SAMPLE_RATE, 1, 16)

                var totalAudioLen: Long = 0
                while (_isRecordingFlow.value && currentCoroutineContext().isActive) {
                    val read = audioRecord?.read(buffer, 0, buffer.size) ?: 0
                    if (read > 0) {
                        os.write(buffer, 0, read)
                        totalAudioLen += read
                        
                        // Obliczenie amplitudy do wizualizacji
                        val maxAmplitude = calculateAmplitude(buffer, read)
                        _amplitudeFlow.value = maxAmplitude
                    }
                }
                
                // Poprawiamy nagłówek na koniec
                updateWavHeader(file, totalAudioLen)
                success = true
            }
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            if (!success) {
                file.delete()
            }
        }
    }

    private fun calculateAmplitude(buffer: ByteArray, readSize: Int): Int {
        var max = 0
        for (i in 0 until readSize step 2) {
            if (i + 1 < readSize) {
                // Konwersja 16-bitowego PCM z little-endian
                val low = buffer[i].toInt() and 0xFF
                val high = buffer[i + 1].toInt() shl 8
                val sample = (high or low).toShort()
                val absSample = Math.abs(sample.toInt())
                if (absSample > max) {
                    max = absSample
                }
            }
        }
        return max
    }

    @Synchronized
    fun stopRecording() {
        _isRecordingFlow.value = false
        recordingJob?.cancel()
        audioRecord?.apply {
            try { stop() } catch (e: Exception) {}
            release()
        }
        audioRecord = null
        _amplitudeFlow.value = 0
    }

    private fun writeWavHeader(
        out: FileOutputStream,
        totalAudioLen: Long,
        totalDataLen: Long,
        longSampleRate: Int,
        channels: Int,
        byteRate: Int
    ) {
        val header = ByteArray(44)
        header[0] = 'R'.code.toByte() // RIFF/WAVE header
        header[1] = 'I'.code.toByte()
        header[2] = 'F'.code.toByte()
        header[3] = 'F'.code.toByte()
        header[4] = (totalDataLen and 0xff).toByte()
        header[5] = (totalDataLen shr 8 and 0xff).toByte()
        header[6] = (totalDataLen shr 16 and 0xff).toByte()
        header[7] = (totalDataLen shr 24 and 0xff).toByte()
        header[8] = 'W'.code.toByte()
        header[9] = 'A'.code.toByte()
        header[10] = 'V'.code.toByte()
        header[11] = 'E'.code.toByte()
        header[12] = 'f'.code.toByte() // 'fmt ' chunk
        header[13] = 'm'.code.toByte()
        header[14] = 't'.code.toByte()
        header[15] = ' '.code.toByte()
        header[16] = 16 // 4 bytes: size of 'fmt ' chunk
        header[17] = 0
        header[18] = 0
        header[19] = 0
        header[20] = 1 // format = 1
        header[21] = 0
        header[22] = channels.toByte()
        header[23] = 0
        header[24] = (longSampleRate and 0xff).toByte()
        header[25] = (longSampleRate shr 8 and 0xff).toByte()
        header[26] = (longSampleRate shr 16 and 0xff).toByte()
        header[27] = (longSampleRate shr 24 and 0xff).toByte()
        val byteRateVal = longSampleRate * channels * byteRate / 8
        header[28] = (byteRateVal and 0xff).toByte()
        header[29] = (byteRateVal shr 8 and 0xff).toByte()
        header[30] = (byteRateVal shr 16 and 0xff).toByte()
        header[31] = (byteRateVal shr 24 and 0xff).toByte()
        header[32] = (channels * byteRate / 8).toByte() // block align
        header[33] = 0
        header[34] = byteRate.toByte() // bits per sample
        header[35] = 0
        header[36] = 'd'.code.toByte()
        header[37] = 'a'.code.toByte()
        header[38] = 't'.code.toByte()
        header[39] = 'a'.code.toByte()
        header[40] = (totalAudioLen and 0xff).toByte()
        header[41] = (totalAudioLen shr 8 and 0xff).toByte()
        header[42] = (totalAudioLen shr 16 and 0xff).toByte()
        header[43] = (totalAudioLen shr 24 and 0xff).toByte()
        out.write(header, 0, 44)
    }

    private fun updateWavHeader(file: File, totalAudioLen: Long) {
        val totalDataLen = totalAudioLen + 36
        RandomAccessFile(file, "rw").use { raf ->
            raf.seek(4) // chunk size
            raf.write((totalDataLen and 0xff).toInt())
            raf.write((totalDataLen shr 8 and 0xff).toInt())
            raf.write((totalDataLen shr 16 and 0xff).toInt())
            raf.write((totalDataLen shr 24 and 0xff).toInt())
            raf.seek(40) // data size
            raf.write((totalAudioLen and 0xff).toInt())
            raf.write((totalAudioLen shr 8 and 0xff).toInt())
            raf.write((totalAudioLen shr 16 and 0xff).toInt())
            raf.write((totalAudioLen shr 24 and 0xff).toInt())
        }
    }
}
