package dz.batna.alzheimerreminder.ui

import android.Manifest
import android.app.KeyguardManager
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.telephony.SmsManager
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import dz.batna.alzheimerreminder.R
import dz.batna.alzheimerreminder.alarm.AlarmScheduler
import dz.batna.alzheimerreminder.data.ActivityItem
import dz.batna.alzheimerreminder.data.AppPrefs
import dz.batna.alzheimerreminder.data.DatabaseHelper
import dz.batna.alzheimerreminder.data.LogItem
import dz.batna.alzheimerreminder.databinding.ActivityReminderBinding
import java.io.File
import java.util.Locale

class ReminderActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private lateinit var binding: ActivityReminderBinding
    private lateinit var db: DatabaseHelper
    private lateinit var prefs: AppPrefs
    private var item: ActivityItem? = null
    private var attempt = 1
    private var mediaPlayer: MediaPlayer? = null
    private var tts: TextToSpeech? = null
    private val autoTimeoutHandler = Handler(Looper.getMainLooper())
    private var userResponded = false
    private val shownAt = System.currentTimeMillis()

    // If no tap within 60 seconds, schedule next retry or mark MISSED (F3)
    private val noResponseRunnable = Runnable {
        if (!userResponded) handleNoResponse()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        wakeAndUnlockScreen()

        binding = ActivityReminderBinding.inflate(layoutInflater)
        setContentView(binding.root)

        db = DatabaseHelper(this)
        prefs = AppPrefs(this)

        val activityId = intent.getLongExtra(AlarmScheduler.EXTRA_ACTIVITY_ID, -1L)
        attempt = intent.getIntExtra(AlarmScheduler.EXTRA_ATTEMPT, 1)
        item = db.getActivity(activityId)

        val current = item ?: run {
            finish()
            return
        }

        binding.tvReminderTitle.text = current.title
        binding.tvReminderTime.text = String.format("%02d:%02d", current.hour, current.minute)
        if (!current.photoPath.isNullOrEmpty() && File(current.photoPath).exists()) {
            binding.ivReminderPhoto.setImageBitmap(BitmapFactory.decodeFile(current.photoPath))
        } else {
            binding.ivReminderPhoto.setImageResource(android.R.drawable.ic_menu_gallery)
        }

        binding.btnDone.setOnClickListener { onDoneClicked() }
        binding.btnLater.setOnClickListener { onLaterClicked() }

        playAudioOrTts(current)
        autoTimeoutHandler.postDelayed(noResponseRunnable, 60_000L)
    }

    private fun wakeAndUnlockScreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val km = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
            km.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun playAudioOrTts(current: ActivityItem) {
        if (!current.audioPath.isNullOrEmpty() && File(current.audioPath).exists()) {
            try {
                mediaPlayer = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    setDataSource(current.audioPath)
                    isLooping = true
                    prepare()
                    start()
                }
                return
            } catch (_: Exception) { }
        }
        tts = TextToSpeech(this, this)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val current = item ?: return
            tts?.language = Locale.getDefault()
            tts?.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            tts?.speak(current.title, TextToSpeech.QUEUE_FLUSH, null, "reminder_tts")
        }
    }

    private fun onDoneClicked() {
        userResponded = true
        val current = item ?: return
        db.insertLog(
            LogItem(
                activityId = current.id,
                activityTitle = current.title,
                scheduledAt = shownAt,
                respondedAt = System.currentTimeMillis(),
                outcome = "DONE",
                attempt = attempt
            )
        )
        clearAndClose(current.id)
    }

    private fun onLaterClicked() {
        userResponded = true
        val current = item ?: return
        db.insertLog(
            LogItem(
                activityId = current.id,
                activityTitle = current.title,
                scheduledAt = shownAt,
                respondedAt = System.currentTimeMillis(),
                outcome = "LATER",
                attempt = attempt
            )
        )
        AlarmScheduler.scheduleFollowUp(this, current.id, current.snoozeMin, attempt = 1)
        clearAndClose(current.id)
    }

    private fun handleNoResponse() {
        val current = item ?: return
        if (attempt < current.maxRepeats) {
            AlarmScheduler.scheduleFollowUp(
                this,
                current.id,
                current.repeatIntervalMin,
                attempt + 1
            )
        } else {
            db.insertLog(
                LogItem(
                    activityId = current.id,
                    activityTitle = current.title,
                    scheduledAt = shownAt,
                    respondedAt = null,
                    outcome = "MISSED",
                    attempt = attempt
                )
            )
            sendMissedSmsIfEnabled(current)
        }
        clearAndClose(current.id)
    }

    private fun sendMissedSmsIfEnabled(current: ActivityItem) {
        if (!prefs.smsAlertsEnabled || prefs.caregiverPhone.isBlank()) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS)
            != PackageManager.PERMISSION_GRANTED
        ) return
        val timeText = String.format("%02d:%02d", current.hour, current.minute)
        val msg = "${getString(R.string.sms_missed_prefix)} ${current.title} ${getString(R.string.sms_at_time)} $timeText"
        try {
            SmsManager.getDefault().sendTextMessage(prefs.caregiverPhone, null, msg, null, null)
        } catch (_: Exception) { }
    }

    private fun clearAndClose(activityId: Long) {
        stopAudio()
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(activityId.toInt())
        finish()
    }

    private fun stopAudio() {
        autoTimeoutHandler.removeCallbacks(noResponseRunnable)
        mediaPlayer?.stop()
        mediaPlayer?.release()
        mediaPlayer = null
        tts?.stop()
        tts?.shutdown()
        tts = null
    }

    override fun onDestroy() {
        stopAudio()
        super.onDestroy()
    }
}
