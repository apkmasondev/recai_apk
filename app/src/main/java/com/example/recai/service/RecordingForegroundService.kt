package com.example.recai.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.util.Log
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.example.recai.MainActivity
import com.example.recai.R
import com.example.recai.data.local.dao.RecordingDao
import com.example.recai.data.local.entity.RecordingEntity
import com.example.recai.data.local.entity.RecordingStatus
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.*
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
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

    /**
     * Zadanie startu nagrywania. stopRecording() czeka na jego zakonczenie,
     * dzieki czemu szybkie start->stop nie zostawia osieroconego wpisu w bazie
     * ani nagrywania dzialajacego po zatrzymaniu serwisu.
     */
    private var startJob: Job? = null
    private var currentRecordingId: Long = NO_RECORDING
    private var startTimeMs: Long = 0L

    /** Chroni przed podwojnym zatrzymaniem (przycisk w UI + akcja w powiadomieniu). */
    private val isStopping = AtomicBoolean(false)

    companion object {
        private const val TAG = "RecordingService"
        const val ACTION_START = "ACTION_START_RECORDING"
        const val ACTION_STOP = "ACTION_STOP_RECORDING"
        const val NOTIFICATION_CHANNEL_ID = "recording_channel"
        const val NOTIFICATION_ID = 1
        private const val NO_RECORDING = -1L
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
            else -> {
                // Serwis wystartowal bez znanej akcji (np. restart przez system).
                // Bez startForeground() w ciagu kilku sekund system ubija proces
                // z ForegroundServiceDidNotStartInTimeException - konczymy od razu.
                Log.w(TAG, "Nieznana akcja: ${intent?.action}, zatrzymuje serwis")
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun startRecording() {
        if (startJob != null) return // nagrywanie juz trwa

        if (!requestAudioFocus()) {
            Log.w(TAG, "Nie uzyskano audio focus")
            notifyUser(getString(R.string.recording_error_focus))
            stopSelf()
            return
        }

        startForegroundCompat()

        startJob = serviceScope.launch {
            val fileName = "REC_${System.currentTimeMillis()}.wav"
            val file = File(filesDir, fileName)

            // Sprzet zajmujemy PRZED zapisem do bazy - inaczej nieudany start
            // zostawialby w bibliotece pusty wpis ze statusem RECORDING.
            val started = audioRecorder.startRecording(file)
            if (!started) {
                Log.e(TAG, "AudioRecord nie wystartowal")
                withContext(Dispatchers.Main) {
                    notifyUser(getString(R.string.recording_error_mic))
                }
                abandonAudioFocus()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return@launch
            }

            startTimeMs = System.currentTimeMillis()
            currentRecordingId = recordingDao.insertRecording(
                RecordingEntity(
                    title = fileName,
                    filePath = file.absolutePath,
                    durationMs = 0L,
                    createdAt = startTimeMs,
                    status = RecordingStatus.RECORDING
                )
            )
        }
    }

    private fun stopRecording() {
        if (!isStopping.compareAndSet(false, true)) return

        serviceScope.launch {
            // Czekamy az start sie domknie - inaczej stop tuz po starcie
            // zostawialby AudioRecord dzialajacy w tle po smierci serwisu.
            startJob?.join()

            val recordedBytes = audioRecorder.stopRecording()
            withContext(Dispatchers.Main) { abandonAudioFocus() }

            if (currentRecordingId != NO_RECORDING) {
                // Dlugosc liczona z faktycznie zapisanych probek PCM, a nie z
                // zegara sciennego - ten drugi zawyzal czas o opoznienie startu
                // sprzetu i rozjezdzal sie z pozycja w odtwarzaczu.
                val durationMs = if (recordedBytes > 0) {
                    recordedBytes * 1000L / AudioRecorder.BYTES_PER_SECOND
                } else {
                    System.currentTimeMillis() - startTimeMs
                }
                val status = if (recordedBytes > 0) RecordingStatus.DONE else RecordingStatus.ERROR
                recordingDao.updateStatus(currentRecordingId, status)
                recordingDao.updateDuration(currentRecordingId, durationMs)

                if (recordedBytes == 0L) {
                    Log.w(TAG, "Nagranie $currentRecordingId nie zawiera probek audio")
                }
            }

            currentRecordingId = NO_RECORDING
            startJob = null
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    /**
     * Od Androida 14 (API 34) uslugi pierwszoplanowe musza deklarowac typ przy
     * starcie. Przekazujemy go jawnie zamiast polegac na wartosci z manifestu.
     */
    private fun startForegroundCompat() {
        val notification = buildNotification()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (e: Exception) {
            // Np. ForegroundServiceStartNotAllowedException gdy aplikacja jest w tle.
            Log.e(TAG, "Nie udalo sie uruchomic uslugi pierwszoplanowej", e)
            stopSelf()
        }
    }

    override fun onAudioFocusChange(focusChange: Int) {
        when (focusChange) {
            // Tylko trwala utrata skupienia audio konczy nagrywanie. Wczesniej
            // reagowalismy takze na LOSS_TRANSIENT i CAN_DUCK, przez co zwykle
            // powiadomienie systemowe przerywalo dlugie nagranie.
            AudioManager.AUDIOFOCUS_LOSS -> {
                Log.i(TAG, "Trwala utrata audio focus - zatrzymuje nagrywanie")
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
            return audioManager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } else {
            @Suppress("DEPRECATION")
            return audioManager.requestAudioFocus(
                this,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
            ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
    }

    private fun abandonAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
            audioFocusRequest = null
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(this)
        }
    }

    private fun notifyUser(message: String) {
        Toast.makeText(applicationContext, message, Toast.LENGTH_LONG).show()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                getString(R.string.notification_channel_recording),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PRIVATE
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = Intent(this, RecordingForegroundService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this, 1, stopIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setContentTitle(getString(R.string.notification_recording_title))
            .setContentText(getString(R.string.notification_recording_text))
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentIntent(pendingIntent)
            .addAction(
                android.R.drawable.ic_media_pause,
                getString(R.string.action_stop),
                stopPendingIntent
            )
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            // Nagranie moze zawierac dane wrazliwe - nie pokazujemy tresci na ekranie blokady.
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        // Awaryjne zwolnienie sprzetu, gdyby serwis zostal ubity bez ACTION_STOP.
        audioRecorder.stopRecording()
        abandonAudioFocus()
        serviceScope.cancel()
        super.onDestroy()
    }
}
