package com.axomiya.tinyasr.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.axomiya.tinyasr.KothaLipiApp
import com.axomiya.tinyasr.MainActivity
import com.axomiya.tinyasr.R
import com.axomiya.tinyasr.asr.EnginePhase
import com.axomiya.tinyasr.i18n.stringsFor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Microphone-typed foreground service so Assamese dictation continues seamlessly
 * when the screen locks or the user switches apps during long sessions.
 */
class DictationService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observerJob: Job? = null
    private var sessionStartWallMs: Long = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as KothaLipiApp
        when (intent?.action) {
            ACTION_STOP -> {
                app.speechEngine.stopListening()
                return START_NOT_STICKY
            }
            else -> {
                sessionStartWallMs = System.currentTimeMillis()
                val notification = buildNotification(app, previewText = null, finalizing = false)
                val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                } else {
                    0
                }
                ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
                if (app.speechEngine.state.value.phase == EnginePhase.READY) {
                    app.speechEngine.startListening()
                }
                observeEngine(app)
            }
        }
        return START_NOT_STICKY
    }

    private fun observeEngine(app: KothaLipiApp) {
        observerJob?.cancel()
        observerJob = serviceScope.launch {
            val nm = getSystemService(NotificationManager::class.java)
            var lastText = ""
            var sawActive = false

            app.speechEngine.state.collect { state ->
                when (state.phase) {
                    EnginePhase.LISTENING -> {
                        sawActive = true
                        val preview = buildString {
                            append(state.committedText)
                            if (state.partialText.isNotEmpty()) {
                                if (state.partialNeedsSpace) append(' ')
                                append(state.partialText)
                            }
                        }.trim().takeLast(140)
                        if (preview != lastText) {
                            lastText = preview
                            nm.notify(NOTIFICATION_ID, buildNotification(app, preview.ifEmpty { null }, false))
                        }
                    }
                    EnginePhase.FINALIZING -> {
                        sawActive = true
                        nm.notify(NOTIFICATION_ID, buildNotification(app, lastText.ifEmpty { null }, true))
                    }
                    EnginePhase.READY, EnginePhase.ERROR -> {
                        if (sawActive) {
                            ServiceCompat.stopForeground(this@DictationService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                            stopSelf()
                        }
                    }
                    else -> Unit
                }
            }
        }
    }

    private fun buildNotification(
        app: KothaLipiApp,
        previewText: String?,
        finalizing: Boolean,
    ): Notification {
        val strings = stringsFor(app.currentUiLanguage())
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val stopIntent = Intent(this, DictationService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val title = if (finalizing) strings.statusFinalizing else "${strings.appTitle} · ${strings.statusListening}"
        val body = previewText ?: strings.livePlaceholder

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_mic)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setWhen(sessionStartWallMs)
            .setUsesChronometer(!finalizing)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openPending)
            .addAction(
                R.drawable.ic_stat_stop,
                strings.stopListening,
                stopPending,
            )
            .build()
    }

    private fun ensureChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Live dictation",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Shows ongoing Assamese speech-to-text recording with a Stop button"
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        observerJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "kothalipi_dictation"
        private const val NOTIFICATION_ID = 1001
        const val ACTION_START = "com.axomiya.tinyasr.action.START_DICTATION"
        const val ACTION_STOP = "com.axomiya.tinyasr.action.STOP_DICTATION"

        fun start(context: Context) {
            val intent = Intent(context, DictationService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, DictationService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
