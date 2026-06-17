package com.example.recai.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.recai.MainActivity
import com.example.recai.data.local.dao.RecordingDao
import com.example.recai.data.local.entity.RecordingEntity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.*
import java.io.File
import javax.inject.Inject

@AndroidEntryPoint
class RecordingForegroundService : Service(), AudioManager.OnAudioFocusChangeListener {

    @Inject
    lateinit var audioRecorder: AudioRecorder

    @Inject
    lateinit var recordingDao: RecordingDao

    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private lateinit var audioManager: AudioManager
    private var audioFocusRequest: AudioFocusRequest? = null

    private var currentRecordingId: Long = -1L
    private var startTimeMs: Long = 0L

    companion object {
        const val ACTION_START = "ACTION_START_RECORDING"
        const val ACTION_STOP = "ACTION_STOP_RECORDING"
        const val NOTIFICATION_CHANNEL_ID = "recording_channel"
        const val NOTIFICATION_ID = 1
    }

    override fun onCreate() {
        super.onCreate()
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> startRecording()
            ACTION_STOP -> stopRecording()
        }
        return START_NOT_STICKY
    }

    private fun startRecording() {
        if (!requestAudioFocus()) {
            // Brak dostępu do mikrofonu (ktoś inny używa)
            stopSelf()
            return
        }

        startForeground(NOTIFICATION_ID, buildNotification())

        serviceScope.launch {
            val fileName = "REC_${System.currentTimeMillis()}.wav"
            val file = File(filesDir, fileName)

            startTimeMs = System.currentTimeMillis()
            val entity = RecordingEntity(
                title = fileName,
                filePath = file.absolutePath,
                durationMs = 0L,
                createdAt = startTimeMs,
                status = "RECORDING"
            )
            currentRecordingId = recordingDao.insertRecording(entity)

            audioRecorder.startRecording(file)
        }
    }

    private fun stopRecording() {
        audioRecorder.stopRecording()
        abandonAudioFocus()

        serviceScope.launch {
            if (currentRecordingId != -1L) {
                val duration = System.currentTimeMillis() - startTimeMs
                recordingDao.updateStatus(currentRecordingId, "DONE")
                recordingDao.updateDuration(currentRecordingId, duration)
            }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    override fun onAudioFocusChange(focusChange: Int) {
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                // Inna aplikacja przejęła audio (np. połączenie przychodzące).
                // Dla bezpieczeństwa zatrzymujemy nagrywanie
                stopRecording()
            }
        }
    }

    private fun requestAudioFocus(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val attributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()

            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(attributes)
                .setAcceptsDelayedFocusGain(false)
                .setOnAudioFocusChangeListener(this)
                .build()
            audioFocusRequest = request
            val res = audioManager.requestAudioFocus(request)
            return res == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } else {
            @Suppress("DEPRECATION")
            val res = audioManager.requestAudioFocus(
                this,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
            )
            return res == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
    }

    private fun abandonAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(this)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                "Nagrywanie w tle",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        
        // Dodajemy akcję stop
        val stopIntent = Intent(this, RecordingForegroundService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this, 1, stopIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setContentTitle("RecAI: Trwa nagrywanie...")
            .setContentText("Aplikacja rejestruje dźwięk z mikrofonu.")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now) // Wbudowana ikonka Androida
            .setContentIntent(pendingIntent)
            .addAction(android.R.drawable.ic_media_pause, "Zatrzymaj", stopPendingIntent)
            .setOngoing(true)
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        audioRecorder.stopRecording()
        serviceScope.cancel()
    }
}
