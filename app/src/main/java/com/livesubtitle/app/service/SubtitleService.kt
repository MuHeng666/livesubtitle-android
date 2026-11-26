package com.livesubtitle.app.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.livesubtitle.app.R
import com.livesubtitle.app.asr.AsrEngine
import com.livesubtitle.app.core.AudioSource
import com.livesubtitle.app.core.EngineConfig
import com.livesubtitle.app.core.SettingsStore
import com.livesubtitle.app.core.SubtitleStyle
import com.livesubtitle.app.subtitle.SubtitleOverlay
import com.livesubtitle.app.translate.TranslationEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SubtitleService : Service() {
    private val job = SupervisorJob()
    private val scope = CoroutineScope(Dispatchers.Main + job)
    private lateinit var settings: SettingsStore
    private var overlay: SubtitleOverlay? = null
    private var asr: AsrEngine? = null
    private var translator: TranslationEngine? = null

    companion object {
        const val ACTION_START = "start"
        const val ACTION_STOP = "stop"
        const val EXTRA_PROJECTION_CODE = "projection_code"
        const val EXTRA_PROJECTION_DATA = "projection_data"
        private const val CHANNEL_ID = "subtitle_channel"
        private const val TAG = "SubtitleService"
    }

    override fun onCreate() {
        super.onCreate()
        settings = SettingsStore(this)
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> startSubtitle(intent)
            ACTION_STOP -> stopSelf()
        }
        return START_STICKY
    }

    @SuppressLint("MissingPermission")
    private fun startSubtitle(intent: Intent) {
        startForeground(1, buildNotification())

        val style = SubtitleStyle(
            textSize = settings.textSize,
            textColor = settings.textColor,
            bgColor = settings.bgColor,
            showOriginal = settings.showOriginal,
            widthDp = settings.widthDp,
            positionY = settings.positionY
        )
        overlay = SubtitleOverlay(this).also { it.show(style) }

        val config = EngineConfig(
            cloudEndpoint = settings.cloudEndpoint,
            cloudKey = settings.cloudKey,
            cloudModel = settings.cloudModel,
            useCloudWhenOnline = true
        )
        translator = TranslationEngine(
            this, config, settings.networkMode,
            settings.sourceLanguage, settings.targetLanguage
        )

        val locale = com.livesubtitle.app.core.LanguageCatalog
            .find(settings.sourceLanguage)?.asrLocale ?: "ja-JP"

        asr = AsrEngine(
            context = this,
            locale = locale,
            onPartial = { text -> overlay?.setPartial(text, settings.showOriginal) },
            onFinal = { text ->
                scope.launch {
                    val translated = translator?.translate(text) ?: text
                    overlay?.setText(text, translated, settings.showOriginal)
                }
            }
        )
        asr?.start()

        if (settings.audioSource == AudioSource.INTERNAL) {
            val code = intent.getIntExtra(EXTRA_PROJECTION_CODE, -1)
            val data = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(EXTRA_PROJECTION_DATA, Intent::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra<Intent>(EXTRA_PROJECTION_DATA)
            }
            if (code != -1 && data != null) {
                val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                val projection = mpm.getMediaProjection(code, data)
                // 内部音频捕获为尽力而为：拿不到数据时系统 ASR 仍走麦克风
                Log.i(TAG, "internal audio projection acquired")
            }
        }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID, "实时字幕", NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val pi = PendingIntent.getActivity(
            this, 0,
            Intent(this, com.livesubtitle.app.ui.MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle("实时字幕运行中")
            .setContentText("点此返回设置")
            .setContentIntent(pi)
            .setOngoing(true)
            .build()
    }

    private fun cleanup() {
        asr?.stop()
        overlay?.hide()
        asr = null
        overlay = null
        translator = null
    }

    override fun onDestroy() {
        cleanup()
        job.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
