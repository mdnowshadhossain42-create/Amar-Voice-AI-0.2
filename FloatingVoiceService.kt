package com.amarvoice.ai

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import java.util.concurrent.Executors
import kotlin.math.abs

class FloatingVoiceService : Service() {

    companion object {
        const val CHANNEL_ID = "amar_voice_ai_bg_channel"
        const val NOTIFICATION_ID = 1001
        const val ACTION_UPDATE_SIZE = "com.amarvoice.ai.UPDATE_SIZE"

        @Volatile
        var isRunning: Boolean = false
            private set
    }

    private lateinit var prefs: PreferencesManager
    private lateinit var windowManager: WindowManager
    private var bubbleView: View? = null
    private var ivMic: ImageView? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private var speechRecognizer: SpeechRecognizer? = null
    private var isListening = false
    private val mainHandler = Handler(Looper.getMainLooper())
    private val bgExecutor = Executors.newSingleThreadExecutor()

    override fun onCreate() {
        super.onCreate()
        prefs = PreferencesManager(this)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        isRunning = true

        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification())
        setupFloatingBubble()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_UPDATE_SIZE) {
            updateBubbleSize()
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        isRunning = false
        stopListening()
        speechRecognizer?.destroy()
        bubbleView?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
        }
        bgExecutor.shutdownNow()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Amar Voice AI Background Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.bg_notification_text)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.bg_notification_title))
            .setContentText(getString(R.string.bg_notification_text))
            .setStyle(NotificationCompat.BigTextStyle().bigText(getString(R.string.bg_notification_text)))
            .setSmallIcon(R.drawable.ic_mic)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    @SuppressLint("InflateParams", "ClickableViewAccessibility")
    private fun setupFloatingBubble() {
        bubbleView = LayoutInflater.from(this).inflate(R.layout.floating_bubble, null)
        ivMic = bubbleView?.findViewById(R.id.ivBubbleMic)
        updateBubbleSize()
        updateBubbleVisual(false)

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 20
            y = 350
        }

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var isClick = false

        bubbleView?.setOnTouchListener { _, event ->
            val lp = layoutParams ?: return@setOnTouchListener false
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = lp.x
                    initialY = lp.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    isClick = true
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (abs(dx) > 12 || abs(dy) > 12) {
                        isClick = false
                    }
                    lp.x = initialX + dx
                    lp.y = initialY + dy
                    windowManager.updateViewLayout(bubbleView, lp)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (isClick) onBubbleTapped()
                    true
                }
                else -> false
            }
        }

        windowManager.addView(bubbleView, layoutParams)
    }

    private fun updateBubbleSize() {
        val density = resources.displayMetrics.density
        val px = (prefs.bubbleSizeDp * density).toInt()
        ivMic?.layoutParams?.let { lp ->
            lp.width = px
            lp.height = px
            ivMic?.layoutParams = lp
        }
    }

    private fun updateBubbleVisual(active: Boolean) {
        mainHandler.post {
            ivMic?.setBackgroundResource(
                if (active) R.drawable.bg_bubble_on else R.drawable.bg_bubble_off
            )
        }
    }

    private fun vibrateBriefly() {
        if (!prefs.vibrateOnTap) return
        val vibrator = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(45, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(45)
        }
    }

    private fun onBubbleTapped() {
        vibrateBriefly()

        // কড়া নিয়ম: API Key না থাকলে ভয়েস AI কখনোই কাজ করবে না
        if (!prefs.hasApiKey()) {
            updateBubbleVisual(false)
            Toast.makeText(
                this,
                "API Key বসানো নেই! প্রথমে Amar Voice AI অ্যাপে গিয়ে আপনার Gemini API Key সেভ করুন।",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        if (isListening) {
            stopListening()
        } else {
            startListening()
        }
    }

    private fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            Toast.makeText(this, "আপনার ফোনে ভয়েস রিকগনিশন সাপোর্ট নেই।", Toast.LENGTH_SHORT).show()
            return
        }

        mainHandler.post {
            if (speechRecognizer == null) {
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)
                speechRecognizer?.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        isListening = true
                        updateBubbleVisual(true)
                    }

                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}

                    override fun onEndOfSpeech() {
                        isListening = false
                        updateBubbleVisual(false)
                    }

                    override fun onError(error: Int) {
                        isListening = false
                        updateBubbleVisual(false)
                    }

                    override fun onResults(results: Bundle?) {
                        isListening = false
                        updateBubbleVisual(false)
                        val spoken = results
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            ?.trim()
                        if (!spoken.isNullOrBlank()) {
                            processWithGeminiAndInsert(spoken)
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {}
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE,
                    if (prefs.isOnlyBangla) "bn-BD" else "bn-BD"
                )
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            }
            speechRecognizer?.startListening(intent)
        }
    }

    private fun stopListening() {
        isListening = false
        updateBubbleVisual(false)
        mainHandler.post {
            try {
                speechRecognizer?.stopListening()
            } catch (_: Exception) {
            }
        }
    }

    private fun processWithGeminiAndInsert(rawText: String) {
        val apiKey = prefs.apiKey
        if (apiKey.isBlank()) return

        bgExecutor.execute {
            val cleaned = GeminiHelper.cleanText(
                rawText = rawText,
                apiKey = apiKey,
                onlyBangla = prefs.isOnlyBangla,
                fixRepeatWords = prefs.fixRepeatWords,
                autoPunctuation = prefs.autoPunctuation,
                toneStyle = prefs.toneStyle
            ) ?: return@execute

            mainHandler.post {
                val inserted = VoiceAccessibilityService.insertTextIntoActiveField(cleaned)
                if (!inserted) {
                    Toast.makeText(
                        this,
                        "কপি করা হয়েছে (যেকোনো বক্সে পেস্ট করুন): $cleaned",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }
}
